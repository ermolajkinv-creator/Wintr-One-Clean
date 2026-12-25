#!/usr/bin/env python3
"""Read official-size inputs, but restore only into private temporary regular files."""
from pathlib import Path
import argparse,ctypes as C, hashlib, os, sys, tempfile, subprocess, zipfile, struct
from check import HERE, Tests, REPORT, digest, checksum, set_sum

PARTS=('boot','dtbo','vbmeta','vbmeta_system','vbmeta_vendor')
SIZES=(67108864,8388608,4096,65536,1048576)
TOTAL=sum(SIZES)
class Plan(C.Structure):
    _fields_=[('source',C.c_char*3),('target',C.c_char*3),('manifest',C.c_char*65),
              ('bytes',C.c_uint64),('recovery',C.c_int)]

def sparse_copy(src,dest):
    assert src.resolve().is_file() and src.stat().st_size in (67108864,8388608)
    with src.open('rb') as f,dest.open('wb') as out:
        zero=bytes(65536)
        for block in iter(lambda:f.read(len(zero)),b''):
            if block!=zero:out.write(block)
            else:out.seek(len(block),1)
        out.truncate()

def metadata(args):
    if args.ota is None:
        return {p:(args.images/(p+'.img')).read_bytes() for p in PARTS[2:]}
    # Local read-only extraction of three exact 4K images with the existing OTA reader.
    if not args.reader:raise ValueError('--reader required with --ota')
    sys.path.insert(0,str(args.reader.resolve()))
    from audit_ota import off,pb,one,Img
    with args.ota.open('rb') as f,zipfile.ZipFile(f) as z:
        f.seek(off(f,z.getinfo('payload.bin')))
        magic,version,length,sig=struct.unpack('>4sQQI',f.read(24))
        assert magic==b'CrAU' and version==2 and length<64*1024**2
        manifest=pb(f.read(length))
        base=f.tell()+sig
        parts={one(d,1).decode():d for d in map(pb,manifest[13])}
        data={p:Img(f,base,parts[p]).read(0,4096) for p in PARTS[2:]}
        Img.operation.cache_clear()
        return data

def write_manifest(backup,source='_a'):
    rows=['TerraBoot/1 rosemary '+source]
    for part in PARTS:
        img=backup/(part+'.img')
        set_sum(img)
        rows.append(f'{img.name} {img.stat().st_size} {digest(img)}')
    manifest=backup/'Manifest.txt'
    manifest.write_text('\n'.join(rows)+'\n')
    set_sum(manifest)

def change_byte(path,position=0):
    with path.open('r+b') as f:
        f.seek(position)
        val=f.read(1)[0]
        f.seek(position)
        f.write(bytes([val^255]))

def exercise(tmp,args):
    images=args.images
    recovery=args.recovery
    suite=Tests(tmp,args.trust_library)
    lib=suite.lib
    for func in (lib.ts_restore,lib.ts_restore_preview):
        func.argtypes=[C.c_char_p]*3+[C.POINTER(Plan),C.c_char_p]
        func.restype=C.c_int
    lib.ts_progress(None)
    dev=tmp/'fixtures';dev.mkdir()
    folder=tmp/'backup';folder.mkdir()
    os.environ['TS_TEST_ACTIVE']='_a'
    os.environ['TS_DEV_FIXTURE']=str(dev)
    def target(part,slot='_b'):return dev/(part+slot)
    def image(part):return folder/(part+'.img')
    meta=metadata(args)
    for part,size in zip(PARTS,SIZES):
        if part in meta:
            assert len(meta[part])==4096
            image(part).write_bytes(meta[part].ljust(size,b'\0'))
        else:sparse_copy(images/(part+'.img'),image(part))
        for slot in ('_a','_b'):
            with target(part,slot).open('wb') as f:f.truncate(size)
    write_manifest(folder)
    def slot_hashes(slot):return [digest(target(p,slot)) for p in PARTS]
    def pristine():return [digest(image(p)) for p in PARTS]
    before=slot_hashes('_a')
    initial=pristine()
    assert before==slot_hashes('_b')
    def preview(ok=True,slot='_a'):
        plan=Plan()
        suite.call('restore_preview',tmp,'backup',slot,C.byref(plan),ok=ok)
        if not ok:assert not plan.manifest
        return plan
    def restore(plan,ok=True,slot='_a'):
        suite.call('restore',tmp,'backup',slot,C.byref(plan) if plan is not None else None,ok=ok)
    # No approval or invalid suffix must fail before any write.
    for slot in ('_b','a','_a/../boot','?',None):preview(False,slot)
    restore(None,False)
    p=preview()
    assert p.bytes==TOTAL and p.source==b'_a' and p.target==b'_b' and p.recovery==0
    assert p.manifest==digest(folder/'Manifest.txt').encode()
    assert before==slot_hashes('_b')
    for key,bad in [('target',b'_a'),('source',b'_b'),('manifest',b'a'*64),('bytes',TOTAL-1),('recovery',1)]:
        stale=Plan.from_buffer_copy(p)
        setattr(stale,key,bad)
        restore(stale,False)
    for slot in ('_a','_b'):
        node=target('vbmeta_vendor',slot)
        with node.open('r+b') as f:f.truncate(65536)
        preview(False)
        with node.open('r+b') as f:f.truncate(SIZES[-1])
    node=target('boot')
    real=node.with_name('temp')
    node.rename(real)
    node.symlink_to(real)
    preview(False)
    node.unlink();os.link(target('boot','_a'),node)
    preview(False)
    node.unlink();real.rename(node)
    # Self-consistent but untrusted files must fail even if manifest and sidecars agree.
    for part,offset in [('boot',32768),('dtbo',8192),('vbmeta',0),('vbmeta_system',4096),('vbmeta_vendor',-1)]:
        img=image(part)
        n=offset%img.stat().st_size
        change_byte(img,n)
        write_manifest(folder)
        suite.call('check_backup',tmp,'backup')
        preview(False)
        change_byte(img,n)
    write_manifest(folder)
    manifest=folder/'Manifest.txt'
    manifest.write_text(manifest.read_text().replace('rosemary','not-there'))
    set_sum(manifest)
    preview(False)
    write_manifest(folder)
    checksum(image('boot')).write_text('0'*64)
    preview(False)
    write_manifest(folder)
    # Approval can be withdrawn after loading the snapshot.
    def deny(name,done,total):
        if name==b'vbmeta_vendor.img' and done==total:os.environ['TS_TEST_ACTIVE']='_b'
    cb=REPORT(deny);lib.ts_progress(cb)
    restore(p,False)
    lib.ts_progress(None);os.environ['TS_TEST_ACTIVE']='_a'
    assert before==slot_hashes('_a')==slot_hashes('_b')
    # Corrupt the first simulated target right before readback; boot stays untouched.
    corrupted=[]
    def damage(name,done,total):
        if name==b'dtbo_b' and done==total and not corrupted:
            corrupted.append(True);change_byte(target('dtbo'))
    cb=REPORT(damage);lib.ts_progress(cb)
    restore(p,False)
    lib.ts_progress(None)
    assert corrupted and before[0]==digest(target('boot')) and before[2:]==slot_hashes('_b')[2:]
    # Swap the removable file once writes have started. Only verified RAM is used.
    writes=[]
    def race(name,done,total):
        if name.endswith(b'_b') and not done:
            if not writes:change_byte(image('boot'))
            writes.append(name)
    cb=REPORT(race);lib.ts_progress(cb)
    restore(p)
    lib.ts_progress(None)
    assert writes==[v for k in ('dtbo','vbmeta_system','vbmeta_vendor','vbmeta','boot') for v in [(k+'_b').encode()]*2]
    assert slot_hashes('_a')==before and slot_hashes('_b')==initial
    assert digest(image('boot'))!=initial[0]
    change_byte(image('boot'))
    print('PASS 1.5 release, preview binding, aliases, bad pins/padding, late denial, readback failure, TOCTOU and write order')
    # Exercise the other pinned boot in isolation, using the same sparse target set.
    if recovery:
        sparse_copy(recovery,image('boot'))
        write_manifest(folder,'_b')
        restore(p,False)
        current=preview()
        assert current.source==b'_b' and current.target==b'_b' and current.recovery==1
        assert current.manifest!=p.manifest
        restore(current)
        assert before==slot_hashes('_a') and pristine()==slot_hashes('_b')
        os.environ['TS_TEST_ACTIVE']='_b'
        reverse=preview(True,'_b')
        assert reverse.target==b'_a' and reverse.recovery==1
        restore(current,False,'_b')
        print('PASS recovery 1.0 release, stale preview refused on active-slot change')
    if args.signed_boot:
        # A third release signed by the same authority is accepted only with
        # the real AVB verifier linked. Never replace the validator with a mock.
        os.environ['TS_TEST_ACTIVE']='_a'
        sparse_copy(args.signed_boot,image('boot'))
        write_manifest(folder)
        old=slot_hashes('_b')
        restore(p,False)
        if args.trust_library:
            trusted=preview()
            assert trusted.recovery==2 and trusted.target==b'_b'
            assert trusted.bytes==TOTAL and trusted.manifest==digest(manifest).encode()
            for part,offset in [('boot',32768),('boot',-64),('boot',-4096),('dtbo',8192),('vbmeta_vendor',0)]:
                img=image(part)
                index=offset%img.stat().st_size
                change_byte(img,index)
                write_manifest(folder)
                preview(False)
                restore(trusted,False)
                change_byte(img,index)
            write_manifest(folder)
            assert before==slot_hashes('_a') and old==slot_hashes('_b')
            restore(trusted)
            assert before==slot_hashes('_a') and pristine()==slot_hashes('_b')
            print('PASS additional AVB-trusted boot, corrupt boot/metadata and mismatched companion images refused')
        else:
            preview(False)
            assert before==slot_hashes('_a') and old==slot_hashes('_b')
            print('PASS additional signed boot refused without AVB verifier')
    allocated=sum(f.stat().st_blocks*512 for f in tmp.rglob('*') if f.is_file())
    print('PASS',suite.count,'backend calls, regular fixtures only. Allocated bytes:',allocated)

if __name__=='__main__':
    if not __debug__:raise SystemExit('Run tests without -O')
    parser=argparse.ArgumentParser()
    parser.add_argument('--images',type=Path,required=True,help='Approved TerraOS 1.5 boot.img, dtbo.img and optional vbmeta*.img')
    parser.add_argument('--recovery',type=Path,help='Approved TerraRecovery 1.0 partition image')
    parser.add_argument('--signed-boot',type=Path,help='Additional signed Terra boot.img outside the two SHA-256 pins')
    parser.add_argument('--trust-library',type=Path,help='Opt in to TERRA_BOOT_TRUST with the host PIC AVB library')
    parser.add_argument('--ota',type=Path,help='Read vbmeta images from this local 1.5 OTA')
    parser.add_argument('--reader',type=Path,help='Directory containing audit_ota.py')
    args=parser.parse_args()
    with tempfile.TemporaryDirectory(dir=HERE) as tmp:exercise(Path(tmp),args)
