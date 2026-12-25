"""Offline inspection of required symbol names in the supplied Terra recovery ELF.
No target binaries are executed. This is a static test, not a linker simulation.
"""
import argparse
import os
from pathlib import Path
import re
import subprocess
import pack

def elf_info(data):
    fd=os.memfd_create("readelf")
    try:
        with os.fdopen(fd,"wb",closefd=False) as f:
            f.write(data)
        info=subprocess.check_output(
            ["readelf","-Wd","--dyn-syms",f"/proc/self/fd/{fd}"],
            pass_fds=(fd,),text=True,env={**os.environ,"LC_ALL":"C"})
    finally:
        os.close(fd)
    return info

def inspect(b):
    info=elf_info(b)
    needs=re.findall(r"\(NEEDED\).*?\[([^]]+)\]",info)
    uses=set()
    exports=set()
    for line in info.splitlines():
        p=re.sub(r"<OS specific>: +10","IFUNC",line).split()
        if len(p)<8 or not p[0].endswith(":") or p[4] not in ("GLOBAL","WEAK"):
            continue
        name=p[7]
        if p[6]=="UND":
            if p[4]=="GLOBAL":
                uses.add(name)
        elif p[5] in ("DEFAULT","PROTECTED"):
            exports.add(name.replace("@@","@"))
            if "@@" in name:
                exports.add(name.split("@@")[0])
    return needs,uses,exports

def symbols(b,entries):
    libs,uses,exports=inspect(b)
    done=set()
    pending=list(libs)
    while pending:
        lib=pending.pop()
        if lib in done:
            continue
        done.add(lib)
        dependencies,_,defs=inspect(entries["system/lib64/"+lib].data)
        exports.update(defs)
        pending.extend(dependencies)
    missing=uses-exports
    pack.need(not missing,"Unresolved frontend references in DT_NEEDED closure: "+str(sorted(missing)))
    print("Matched",len(uses),"strong ELF imports in",len(done),"linked ramdisk libraries")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",type=Path,required=True)
    parser.add_argument("--binary",type=Path,required=True)
    args=parser.parse_args()
    content=pack.pinned_contents(args.source)
    pack.pinned_crypto(content)
    symbols(pack.elf(args.binary,content),content)
