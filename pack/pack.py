"""Read-only boot v2, ramdisk and ELF helpers for the TerraRecovery source port."""
import dataclasses
import gzip
import hashlib
import os
import re
import struct
import subprocess

SOURCE_SHA = "46636b57a9f8b91344237d68661ded52fd03f11c7d265429c940cb708c0a9aef"
CRYPTO_SHA = "741621c6ea2f8984dc1fc335faf845a6bfcc411fcec078379c02f0a32a82147d"
KEY_SHA = "69259e8967b786783a685c008332406ae555d6539618c7298531a24495def0e5"
PART_SIZE = 67108864
TRAILER = "TRAILER!!!"

def need(ok, what):
    if not ok:
        raise ValueError(what)

def sha(b):
    return hashlib.sha256(b).hexdigest()

def align(n, step=2048):
    return (n + step - 1) // step * step

def le(b, off):
    return struct.unpack_from("<I",b,off)[0]

def imagesig(args, source):
    """Check a newly built boot with the pinned public AVB key for port/check_image.py."""
    need(source.is_file() and source.name=="boot.img" and source.stat().st_size==PART_SIZE,
         "Use a signed, 64 MiB image named boot.img")
    need(args.public_key.stat().st_size==520 and sha(args.public_key.read_bytes())==KEY_SHA,
         "Unexpected release PUBLIC key")
    result=subprocess.run([args.avbroot, "avb", "verify", "--input", source,
                           "--public-key", args.public_key, "--fail-if-missing"],
                          capture_output=True,text=True)
    need(result.returncode == 0, "avbroot failed: "+result.stderr[-1100:])
    print("AVB signature and hash descriptor verified for",source,flush=True)

def boot_id(kernel,rd,dtb):
    # Legacy boot v2 section identifier used by mkbootimg. AVB authenticates the image.
    h=hashlib.sha1()
    for data in (kernel,rd,b"",b"",dtb):
        h.update(data)
        h.update(struct.pack("<I",len(data)))
    return h.digest()

def sections(image):
    need(image[:8]==b"ANDROID!" and le(image,36)==2048 and le(image,40)==2 and
         le(image,1644)==1660 and not le(image,24) and not le(image,1632),"Not expected boot v2")
    n,r,d=le(image,8),le(image,16),le(image,1648)
    i=align(2048+n)
    j=align(i+r)
    need(align(j+d)==len(image),"Unexpected boot sections")
    h,k,g,t=image[:2048],image[2048:2048+n],image[i:i+r],image[j:j+d]
    need(not any(image[2048+n:i]) and not any(image[i+r:j]) and not any(image[j+d:]),
         "Unexpected data in section padding")
    need(h[576:596]==boot_id(k,g,t),"Invalid boot section identifier")
    return h,k,g,t

@dataclasses.dataclass
class Entry:
    name:str
    fields:tuple
    data:bytes
    start:int
    end:int

def archive(buf):
    archive={}
    i=0
    while i+110<=len(buf):
        begin=i
        need(buf[i:i+6]==b"070701","Expected newc ramdisk")
        f=tuple(int(buf[i+6+j*8:i+14+j*8],16) for j in range(13))
        l=f[11]
        need(l>0 and i+110+l<=len(buf) and buf[i+109+l]==0,"Invalid CPIO name")
        name=buf[i+110:i+109+l].decode("utf-8")
        start=align(i+110+l,4)
        end=start+f[6]
        i=align(end,4)
        need(name not in archive and i<=len(buf),"Duplicate or truncated CPIO entry")
        archive[name]=Entry(name,f,buf[start:end],begin,i)
        if name==TRAILER:
            need(i==len(buf),"Unexpected data after CPIO trailer")
            return archive
    raise ValueError("Missing newc trailer")

def pinned_contents(path):
    """Read the exact 1.1 release for the link library and offline ELF checks only."""
    need(path.is_file() and path.stat().st_size==PART_SIZE, "Expected 64 MiB boot file")
    data=path.read_bytes()
    need(sha(data)==SOURCE_SHA, "Expected original TerraRecovery 1.1 maltose boot")
    need(data[-64:-60]==b"AVBf", "Missing AVB footer")
    size=int.from_bytes(data[-52:-44],"big")
    need(2048<size<len(data)-64,"Invalid AVB image length")
    ram=sections(data[:size])[2]
    return archive(gzip.decompress(ram))

def pinned_crypto(entries):
    lib=entries["system/lib64/libcrypto.so"].data
    need(lib.startswith(b"\x7fELF") and sha(lib)==CRYPTO_SHA,
         "Unexpected TerraRecovery 1.1 libcrypto.so")
    return lib

def elf(binary,contents):
    b=binary.read_bytes()
    need(64<=len(b)<20*1024**2 and b[:7]==b"\x7fELF\x02\x01\x01","Expected little-endian ELF64")
    typ,machine=struct.unpack_from("<HH",b,16)
    need(typ in (2,3) and machine==183,"Expected AArch64 executable or PIE")
    start,phoff=struct.unpack_from("<QQ",b,24)
    phsize,phcount=struct.unpack_from("<HH",b,54)
    need(phsize==56 and 0<phcount<=96 and phoff+phcount*56<=len(b),"Invalid program headers")
    runnable=False
    interp=None
    for i in range(phcount):
        kind,flags,offset,va,pa,n,mem,alignment=struct.unpack_from("<IIQQQQQQ",b,phoff+i*phsize)
        need(offset+n<=len(b),"Truncated ELF segment")
        if kind==1:
            need(flags&3!=3,"Writable executable segment")
            runnable|=bool(flags&1 and va<=start<va+n and mem>=n)
        if kind==3:
            need(interp is None,"Multiple ELF interpreters")
            interp=b[offset:offset+n]
    need(runnable,"ELF entry point is not executable")
    if interp is not None:
        need(typ==3 and interp==b"/system/bin/linker64\0" and "system/bin/linker64" in contents,
             "Unexpected Android dynamic linker")
    dyn=subprocess.check_output(["readelf","-dW",binary],text=True,env={**os.environ,"LC_ALL":"C"})
    deps=re.findall(r"\(NEEDED\).*?\[([^]]+)\]",dyn)
    need(not deps or interp is not None,"Dynamic dependencies without an interpreter")
    for lib in deps:
        need("/" not in lib and "system/lib64/"+lib in contents,"Missing ramdisk dependency "+lib)
    print("ELF64 AArch64 dependencies:",", ".join(deps) or "static")
    return b

if __name__=="__main__":
    raise SystemExit("Read-only library. No boot image builder is provided.")
