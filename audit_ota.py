"""Read-only, offline OTA structure and runtime care map QA for rosemary.
Validation supplements (does not replace) full signature + AVB verification.
Reads only selected payload operations into RAM, never writes partition data.
"""
import os,json
import base64,bisect,bz2,functools,hashlib,io,lzma,re,ssl,struct,subprocess,sys,zipfile
from pathlib import Path
if not __debug__: raise RuntimeError("Run without -O")

def varint(buf,pos):
    v=0
    for shift in range(0,70,7):
        x=buf[pos];pos+=1
        v|=(x&127)<<shift
        if not (x&128):return v,pos
    raise ValueError('bad varint')

def pb(buf):
    pos=0; d={}
    while pos<len(buf):
        tag,pos=varint(buf,pos)
        typ=tag&7
        if typ==0:v,pos=varint(buf,pos)
        else:
            if typ==2:n,pos=varint(buf,pos)
            else:n={1:8,5:4}[typ]
            v=buf[pos:pos+n]; pos+=n;assert len(v)==n
        d.setdefault(tag>>3,[]).append(v)
    return d

def one(d,k,default=None):
    if k not in d and default is not None:return default
    v,=d[k];return v

def off(f,z):
    f.seek(z.header_offset)
    hdr=f.read(30)
    assert hdr[:4]==b'PK\3\4' and z.compress_type==zipfile.ZIP_STORED
    return f.tell()+sum(struct.unpack_from('<HH',hdr,26))

class Img:
    def __init__(self,f,base,p):
        self.f=f;self.base=base
        self.name=one(p,1).decode()
        self.blocks=one(pb(one(p,7)),1)//4096
        self.ops=[];self.spans=[]
        for i,v in enumerate(p[8]):
            d=pb(v); size=0
            for raw in d[6]:
                x=pb(raw)
                a=one(x,1);length=one(x,2)
                self.spans.append((a,a+length,i,size));size+=length
            self.ops.append((d,size))
        self.spans.sort();self.starts=[s[0] for s in self.spans]
        assert self.spans[-1][1]==self.blocks and self.starts[0]==0
        assert all(p[1]==q[0] for p,q in zip(self.spans,self.spans[1:]))
    @functools.lru_cache(maxsize=5)
    def operation(self,i):
        d,size=self.ops[i];typ=one(d,1)
        if typ==6:return None
        self.f.seek(self.base+one(d,2,0))
        data=self.f.read(one(d,3))
        if 8 in d: assert one(d,8)==hashlib.sha256(data).digest()
        if typ==1:data=bz2.decompress(data)
        elif typ==8:data=lzma.decompress(data)
        elif typ==14:data=subprocess.check_output(['zstd','-dc'],input=data)
        else: assert typ==0,typ
        assert len(data)==4096*size
        return data
    def read(self,offset,n):
        assert offset>=0 and 0<=n<=10485760 and offset+n<=self.blocks*4096
        data=b''
        while n:
            block=offset//4096;j=bisect.bisect_right(self.starts,block)-1
            a,b,i,k=self.spans[j]
            chunk=self.operation(i)
            start=(k-a)*4096+offset
            take=min(b*4096-offset,n);assert take>0
            data+=b'\0'*take if chunk is None else chunk[start:start+take]
            n-=take;offset+=take
        return data
    def avb(self):
        footer=self.read(self.blocks*4096-64,64)
        magic,ma,mi,size,offset,n=struct.unpack_from('>4sIIQQQ',footer)
        assert magic==b'AVBf' and size%4096==0
        header=self.read(offset,n)
        assert header[:4]==b'AVB0'
        aux=256+struct.unpack_from('>Q',header,12)[0]
        off,total=struct.unpack_from('>QQ',header,96)
        pos=aux+off;end=pos+total;props={};image_size=None
        while pos<end:
            tag,ln=struct.unpack_from('>QQ',header,pos)
            part=header[pos+16:pos+16+ln]
            if tag==0:
                x,y=struct.unpack_from('>QQ',part)
                props[part[16:16+x].decode()]=part[17+x:17+x+y].decode()
            elif tag==1:
                image_size=struct.unpack_from('>Q',part,4)[0]
            pos+=16+ln
        assert pos==end and image_size==size
        return size//4096,props['com.android.build.'+self.name+'.fingerprint']
    def inode(self,ino,hash_only=False):
        sb=self.read(1024,1024)
        assert sb[56:58]==b'\x53\xef' and struct.unpack_from('<I',sb,24)[0]==2
        inodes_per_group=struct.unpack_from('<I',sb,40)[0]
        inode_size=struct.unpack_from('<H',sb,88)[0]
        gd_size=max(32,struct.unpack_from('<H',sb,254)[0])
        group,index=divmod(ino-1,inodes_per_group)
        table=struct.unpack('<I',self.read(4096+group*gd_size+8,4))[0]
        inode=self.read(table*4096+inode_size*index,inode_size)
        size=struct.unpack_from('<I',inode,4)[0]
        assert size<(200000000 if hash_only else 10000000)
        assert struct.unpack_from('<I',inode,32)[0]&0x80000
        def extents(buf,limit):
            magic,entries,max_entries,depth=struct.unpack_from('<HHHH',buf,0)
            assert magic==0xf30a and depth<=limit
            for i in range(entries):
                if depth:
                    _,lo,hi=struct.unpack_from('<IIH',buf,12+i*12)
                    yield from extents(self.read((hi<<32|lo)*4096,4096),depth-1)
                else:
                    log,ln,hi,lo=struct.unpack_from('<IHHI',buf,12+i*12)
                    assert 0<ln<=32768
                    yield log*4096,(hi<<32|lo)*4096,ln*4096
        data=hashlib.sha256() if hash_only else bytearray()
        append=data.update if hash_only else data.extend
        offset=0
        for log,physical,n in extents(inode[40:100],3):
            assert offset<=log<size
            if log>offset:append(b'\0'*(log-offset))
            offset=log
            n=min(n,size-offset)
            while n:
                take=min(n,1024*1024)
                append(self.read(physical,take))
                n-=take;offset+=take;physical+=take
        if offset<size:append(b'\0'*(size-offset))
        return data.hexdigest() if hash_only else bytes(data)
    def resolve(self,path,hash_only=False):
        ino=2
        for part in path.strip('/').split('/'):
            buf=self.inode(ino)
            ix=0
            while ix<len(buf):
                child,rec,ln,typ=struct.unpack_from('<IHBB',buf,ix)
                assert rec>=8 and ix+rec<=len(buf)
                if child and buf[ix+8:ix+8+ln].decode()==part:
                    ino=child;break
                ix+=rec
            else:raise FileNotFoundError(path)
        return self.inode(ino,hash_only)

def keyvalues(data):
    return dict(line.split('=',1) for line in data.decode().splitlines() if '=' in line and not line.startswith('#'))
def audit(path):
    print('QA',path)
    issues=[]
    with open(path,'rb') as f,zipfile.ZipFile(path) as z:
        zn={i.filename:i for i in z.infolist()}
        assert len(zn)==len(z.infolist())
        m=keyvalues(z.read('META-INF/com/android/metadata'))
        assert m['ota-type']=='AB' and 'maltose' in m['pre-device'].split(',')
        md=pb(z.read('META-INF/com/android/metadata.pb'))
        assert one(md,1)==1 and not any(one(md,k,0) for k in (2,3,7,9))
        pre=pb(one(md,5));post=pb(one(md,6))
        assert m['pre-device']=='|'.join(x.decode() for x in pre[1])
        assert m['post-build']=='|'.join(x.decode() for x in post[2])
        assert str(one(post,4))==m['post-timestamp']
        assert all(m[key]==one(post,j).decode() for key,j in [('post-build-incremental',3),('post-sdk-level',5),('post-security-patch-level',6)])
        assert all(m[one(p,1).decode()]==one(p,2).decode() for p in map(pb,md[4]))
        partition_fps={one(p,1).decode():one(p,3).decode() for p in map(pb,post[7])}
        a=off(f,zn['payload.bin']);f.seek(a)
        magic,version,ml,sl=struct.unpack('>4sQQI',f.read(24))
        assert magic==b'CrAU' and version==2
        manifest=pb(f.read(ml));assert one(manifest,3,4096)==4096 and one(manifest,12,0)==0
        assert int(m['post-timestamp'])==one(manifest,14)
        prop=keyvalues(z.read('payload_properties.txt'))
        assert int(prop['FILE_SIZE'])==zn['payload.bin'].file_size
        assert int(prop['METADATA_SIZE'])==24+ml
        f.seek(a)
        assert base64.b64encode(hashlib.sha256(f.read(24+ml)).digest()).decode()==prop['METADATA_HASH']
        for field in ('ota-property-files','ota-streaming-property-files'):
            for item in m[field].strip().split(','):
                name,offset,size=item.split(':')
                if name=='payload_metadata.bin': expected=(a,24+ml+sl)
                else:
                    entry=zn['META-INF/com/android/'+name if name in ('metadata','metadata.pb') else name]
                    expected=off(f,entry),entry.file_size
                assert (int(offset),int(size))==expected,(name,offset,size,expected)
        f.seek(a);remain=zn['payload.bin'].file_size;h=hashlib.sha256()
        while remain:
            chunk=f.read(min(1048576,remain));assert chunk
            h.update(chunk);remain-=len(chunk)
        assert base64.b64encode(h.digest()).decode()==prop['FILE_HASH']
        pieces={one(d,1).decode():d for d in map(pb,manifest[13])}
        base=a+24+ml+sl
        dynamic={n.decode() for g in pb(one(manifest,15))[1] for n in pb(g)[3]}
        print('  AB metadata, offsets, payload hash and metadata hash verified')
        print('  build',m['post-build'],'SDK',m['post-sdk-level'],'security patch',m['post-security-patch-level'])
        for name in ('vbmeta','vbmeta_system','vbmeta_vendor'):
            img=Img(f,base,pieces[name]);vb=img.read(0,256)
            assert vb[:4]==b'AVB0'
            flags=struct.unpack_from('>I',vb,120)[0]
            if flags: issues.append(name+' flags='+str(flags))
        seen=set()
        for partition in pb(z.read('care_map.pb'))[1]:
            part=pb(partition)
            name,ranges,id,fp=[one(part,n).decode() for n in range(1,5)]
            assert name not in seen;seen.add(name)
            assert id=='ro.'+name+'.build.fingerprint'
            img=Img(f,base,pieces[name])
            blocks,avb_fp=img.avb()
            count,*points=map(int,ranges.split(','))
            assert len(points)==count and count>=2 and count%2==0 and 0<=points[0]<points[-1]<=blocks
            assert all(x<y for x,y in zip(points,points[1:]))
            if points!=[0,blocks]:issues.append(name+' sparse range')
            if avb_fp!=fp:issues.append(name+' care vs AVB property mismatch')
            for candidate in ('/system/build.prop','/etc/build.prop','/build.prop'):
                try: contents=img.resolve(candidate)
                except (FileNotFoundError, UnicodeError):continue
                props=keyvalues(contents)
                if id in props: break
            else:raise ValueError('Missing '+id)
            assert props[id]==partition_fps[name],(name,props[id],partition_fps[name])
            if props[id]!=fp:issues.append(name+' runtime mismatch, post-install partition scan will not run')
            print(' ',name,str(points[-1])+'/'+str(blocks),'blocks end','AVB=care',avb_fp==fp,'build.prop=care',props[id]==fp)
            if os.environ.get('TERRA_MANIFEST_DIR') and name in ('system','product','system_ext'):
                hashes=json.loads((Path(os.getenv('TERRA_MANIFEST_DIR'))/(name+'.json')).read_text())
                for fpath,expected in hashes.items():
                    assert img.resolve(fpath,True)==expected,(name,fpath,'hash mismatch')
                print('   verified',len(hashes),'files against',name+'.json',flush=True)
            if name=='product':
                for path in ('/app/ExactCalculator','/app/Recorder'):
                    try:img.resolve(path)
                    except FileNotFoundError:continue
                    raise AssertionError(path)
                print('   No legacy calculator or recorder packages')
            if name=='system':
                cert=ssl.PEM_cert_to_DER_cert(z.read('META-INF/com/android/otacert').decode())
                with zipfile.ZipFile(io.BytesIO(img.resolve('/system/etc/security/otacerts.zip'))) as certs:
                    assert cert in [ssl.PEM_cert_to_DER_cert(certs.read(n).decode()) for n in certs.namelist() if n.endswith('pem')]
                    print('   OTA signing certificate included in /system/etc/security/otacerts.zip')
                assert props['ro.build.fingerprint']==m['post-build']
                assert props['ro.build.version.sdk']==m['post-sdk-level']
                assert props['ro.build.version.incremental']==m['post-build-incremental']
                assert props['ro.build.version.security_patch']==m['post-security-patch-level']
        assert seen==dynamic=={'system','product','system_ext','vendor'}
    for problem in issues: print('  NOTICE',problem)
    return issues

if __name__=='__main__':
    issues=[item for file in sys.argv[1:] for item in audit(file)]
    if not sys.argv[1:]:raise SystemExit('usage: audit_ota.py ROM.zip ...')
    if issues:raise SystemExit(2)
