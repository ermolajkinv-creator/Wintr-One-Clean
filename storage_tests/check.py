#!/usr/bin/env python3
"""Offline Linux tests. The regular-file backend is compile-time disabled on Android."""
import ctypes as C
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile

HERE=Path(__file__).resolve().parent
SRC=HERE.parent/'app'/'storage.c'
FLAGS=['gcc','-fPIC','-shared','-std=c11','-O2','-Wall','-Wextra','-Werror',
       '-D_FORTIFY_SOURCE=2','-Wl,-z,defs']
class Entry(C.Structure):
    _fields_=[('name',C.c_char*256),('size',C.c_uint64),('dir',C.c_int)]
P=C.POINTER(Entry)
LIBC=C.CDLL(None)
LIBC.free.argtypes=[C.c_void_p]
LIBC.free.restype=None
REPORT=C.CFUNCTYPE(None,C.c_char_p,C.c_uint64,C.c_uint64)

def digest(path):
    with open(path,'rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def checksum(path):
    return path.with_name(path.name+'.sha256')

def set_sum(path):
    checksum(path).write_text(digest(path)+'  '+path.name+'\n')

def build(tmp,trust_library=None):
    live=tmp/'prod.so'
    auth=[] if trust_library is None else ['-DTERRA_BOOT_TRUST',trust_library.resolve(strict=True)]
    subprocess.run([*FLAGS,SRC,*auth,'-lcrypto','-o',live],check=True)
    # The production build must never fall back to ordinary files for partitions.
    assert b'TS_DEV_FIXTURE' not in live.read_bytes()
    obj=tmp/'mock.so'
    subprocess.run([*FLAGS,'-DTS_HOST_TEST',SRC,*auth,'-lcrypto','-o',obj],check=True)
    lib=C.CDLL(str(obj))
    string=C.c_char_p
    for func,fields in [
        ('ts_list',[string,string,C.POINTER(P),C.POINTER(C.c_size_t)]),
        ('ts_sha256',[string,string,string]),
        ('ts_verify',[string,string]),
        ('ts_copy',[string,string,string]),
        ('ts_backup',[string,string,string]),
        ('ts_check_backup',[string,string])]:
        getattr(lib,func).argtypes=fields+[string]
        getattr(lib,func).restype=C.c_int
    lib.ts_progress.argtypes=[C.c_void_p]
    lib.ts_progress.restype=None
    return lib

class Tests:
    def __init__(self,tmp,trust_library=None):
        self.base=tmp
        self.lib=build(tmp,trust_library)
        self.count=0
        self.events=[]
        self.cb=REPORT(lambda name,done,total:self.events.append((name,done,total)))
        self.lib.ts_progress(self.cb)
    def call(self,op,*args,ok=True):
        err=C.create_string_buffer(256)
        raw=[os.fsencode(arg) if isinstance(arg,(Path,str)) else arg for arg in args]
        rc=getattr(self.lib,'ts_'+op)(*raw,err)
        assert (rc==0 and not err.value) if ok else (rc==-1 and err.value),(op,args,rc,err.value)
        self.count+=1
    def ls(self,root,rel='',ok=True):
        out=P();size=C.c_size_t(300)
        self.call('list',root,rel,C.byref(out),C.byref(size),ok=ok)
        if not ok:assert not out and size.value==0
        try:return [(out[i].name.decode(),out[i].size,out[i].dir) for i in range(size.value)]
        finally:LIBC.free(out)
    def files(self):
        src=self.base/'sdcard';src.mkdir()
        dest=self.base/'otg';dest.mkdir()
        hidden=self.base/'private';hidden.mkdir()
        victim=hidden/'protected';victim.write_bytes(b'protected')
        (src/'folder').mkdir()
        (src/'folder'/'nested.txt').write_bytes(b'abc')
        (src/'link').symlink_to(victim)
        (src/'dirlink').symlink_to(hidden)
        os.mkfifo(src/'pipe')
        (src/'bad\nname').write_bytes(b'bad')
        (src/'abc').write_bytes(b'abc')
        (src/'zero').touch()
        assert self.ls(src)==[('folder',0,1),('abc',3,0),('zero',0,0)]
        assert self.ls(src,'folder')==[('nested.txt',3,0)]
        assert self.ls(dest)==[]
        for bad in ['../private','./folder','folder/..','/tmp','dirlink','folder//x','abc']:
            self.ls(src,bad,False)
        self.ls(src/'dirlink','',False)
        buf=C.create_string_buffer(65)
        for bad in ['../private/protected','dirlink/protected','link','pipe','folder','/abc','',
                    'folder//nested.txt','folder/../abc','./abc','bad\nname','x'*257,'x'*4100]:
            self.call('sha256',src,bad,buf,ok=False)
            assert not buf.value
        for rel in ['abc','zero','folder/nested.txt']:
            self.call('sha256',src,rel,buf)
            assert buf.value.decode()==digest(src/rel)
        self.call('verify',src,'abc',ok=False)
        sha=digest(src/'abc')
        side=checksum(src/'abc')
        for record in [sha,sha.upper()+'\r\n',sha+'  abc\n',sha+' *abc\r\n']:
            side.write_text(record)
            self.call('verify',src,'abc')
        for record in ['',sha+'  other',sha+'  ../abc',sha+'\x00',sha+'\n'+sha,'0'*64,'x'*514]:
            side.write_text(record)
            self.call('verify',src,'abc',ok=False)
        side.unlink()
        side.symlink_to(victim)
        self.call('verify',src,'abc',ok=False)
        self.call('copy',src,'abc',src/'dirlink',ok=False)
        (dest/'abc').symlink_to(victim)
        self.call('copy',src,'abc',dest,ok=False)
        (dest/'zero.sha256').symlink_to(victim)
        self.call('copy',src,'zero',dest,ok=False)
        assert victim.read_bytes()==b'protected' and not (dest/'zero').exists()
        self.call('copy',src,'folder/nested.txt',dest)
        assert (dest/'nested.txt').read_bytes()==b'abc'
        self.call('verify',dest,'nested.txt')
        self.call('copy',src,'folder/nested.txt',dest,ok=False)
        assert (dest/'nested.txt').read_bytes()==b'abc'
        (dest/'nested.txt.sha256').unlink()
        self.call('copy',src,'folder/nested.txt',dest,ok=False)
        assert (dest/'nested.txt').read_bytes()==b'abc'
        free=os.statvfs(dest)
        available=free.f_bavail*free.f_frsize
        if available<2**40:
            with (src/'too-large').open('wb') as f:f.truncate(available+4096)
            self.call('copy',src,'too-large',dest,ok=False)
            assert not (dest/'too-large').exists()
        name='Уровень Terra №1.zip' 
        data=src/name
        with data.open('wb') as f:
            f.seek(9*1024*1024+777);f.write(b'end')
        self.events.clear()
        self.call('copy',src,name,dest)
        assert digest(data)==digest(dest/name)
        assert len(self.events)==8 and all(0<=done<=size for _,done,size in self.events)
        self.call('verify',dest,name)
        with (dest/name).open('r+b') as f:f.write(b'X')
        self.call('verify',dest,name,ok=False)
        # Truncation and extension after fstat must both be caught.
        for mode in ('ab','wb'):
            def change(_name,done,total):
                if not done:
                    with data.open(mode) as f:f.write(b'X')
            callback=REPORT(change)
            self.lib.ts_progress(callback)
            self.call('sha256',src,name,buf,ok=False)
        self.lib.ts_progress(None)
        self.call('sha256',src,'abc',buf)
        assert buf.value.decode()==sha
        print('PASS browsing, path rejection, SHA-256, sidecars, exclusive copy and mutation detection')
    def backups(self):
        dev=self.base/'fixtures';dev.mkdir()
        dest=self.base/'removable';dest.mkdir()
        os.environ['TS_DEV_FIXTURE']=str(dev)
        folder=C.create_string_buffer(256)
        parts={'boot':67108864,'dtbo':8388608,'vbmeta':4096,
               'vbmeta_system':65536,'vbmeta_vendor':1048576}
        for part,size in parts.items():
            path=dev/(part+'_b')
            with path.open('wb') as f:
                f.write(part.encode());f.seek(size-4);f.write(b'TAIL')
        for slot in ('','a','_a','_c','_b/..','../boot'):
            self.call('backup',dest,slot,folder,ok=False)
            assert not folder.value
        for part,value in [('boot',67108352),('boot',67109376),('dtbo',8388609),('vbmeta',3584),
                           ('vbmeta',16*1024*1024+512),('vbmeta_vendor',65537)]:
            path=dev/(part+'_b')
            with path.open('r+b') as f:f.truncate(value)
            self.call('backup',dest,'_b',folder,ok=False)
            with path.open('r+b') as f:
                f.truncate(parts[part]);f.seek(parts[part]-4);f.write(b'TAIL')
        old=dev/'vbmeta_b'
        old.rename(dev/'alias')
        old.symlink_to(dev/'alias')
        self.call('backup',dest,'_b',folder,ok=False)
        old.unlink();(dev/'alias').rename(old)
        assert not list(dest.iterdir())
        hashes={part:digest(dev/(part+'_b')) for part in parts}
        self.call('backup',dest,'_b',folder)
        rel=folder.value.decode()
        assert rel.startswith('TerraBoot-b-')
        backup=dest/rel
        assert len(list(backup.iterdir()))==12
        manifest=backup/'Manifest.txt'
        lines=manifest.read_text().splitlines()
        assert lines[0]=='TerraBoot/1 rosemary _b'
        for part,size in parts.items():
            image=backup/(part+'.img')
            assert image.stat().st_size==size
            assert digest(image)==hashes[part]==digest(dev/(part+'_b'))
            assert f'{part}.img {size} {hashes[part]}' in lines
            assert checksum(image).read_text()==hashes[part]+'  '+image.name+'\n'
        self.call('check_backup',dest,rel)
        self.call('check_backup',backup,'')
        # Changing a valid sidecar alone must not replace the manifest's image digest.
        image=backup/'vbmeta.img'
        original=image.read_bytes()
        image.write_bytes(b'Z'+original[1:])
        self.call('check_backup',dest,rel,ok=False)
        set_sum(image)
        self.call('check_backup',dest,rel,ok=False)
        image.write_bytes(original);set_sum(image)
        orig_manifest=manifest.read_bytes()
        for bad in [b'bad',orig_manifest.replace(b'rosemary',b'other'),orig_manifest+b'\n',
                    orig_manifest.replace(b'_b',b'_c'),orig_manifest.replace(b'65536',b'65000')]:
            manifest.write_bytes(bad);set_sum(manifest)
            self.call('check_backup',dest,rel,ok=False)
        manifest.write_bytes(orig_manifest);set_sum(manifest)
        image.unlink()
        image.symlink_to(dev/'vbmeta_b')
        self.call('check_backup',dest,rel,ok=False)
        image.unlink();image.write_bytes(original)
        self.call('check_backup',dest,rel)
        checksum(manifest).unlink()
        self.call('check_backup',dest,rel,ok=False)
        print('PASS five full partitions, oversized vbmeta preservation, manifest checks and link rejection')

if __name__=='__main__':
    if not __debug__:raise SystemExit('Run tests without -O')
    with tempfile.TemporaryDirectory(dir=HERE) as tmp:
        suite=Tests(Path(tmp))
        suite.files()
        suite.backups()
        print('PASS',suite.count,'backend calls, host-only temporary files')
