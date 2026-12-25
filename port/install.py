#!/usr/bin/env python3
"""Install sources in a dedicated clean checkout. No flash, no signing."""
import argparse, os, shutil, tempfile
from pathlib import Path
from prepare import DEVICE, REC, ROOT, digest, check, source, stage

def install(tree,ota,frontend):
    source(tree)
    target=tree/DEVICE
    modules=tree/REC/'terra'
    check(not os.path.lexists(target) and not os.path.lexists(modules),'Existing device/terra directory, refusing to merge')
    check(target.parent.resolve()==target.parent and target.parent.is_dir(),'Need a dedicated OrangeFox checkout')
    with tempfile.TemporaryDirectory(dir=tree,prefix='.terra-port-') as tmp:
        temp=Path(tmp)
        local=temp/'src'
        stage(tree,ota,local,frontend)
        source(tree)
        originals=[]
        added=[]
        try:
            for dst in (modules,target):
                dst.mkdir()
                added.append(dst)
                src=local/dst.relative_to(tree)
                shutil.copytree(src,dst,dirs_exist_ok=True)
            for name in ('data.cpp','twrp.cpp','Android.mk'):
                dst=tree/REC/name
                old=temp/(name+'.bak')
                shutil.copy2(dst,old)
                originals.append((old,dst))
                os.replace(local/REC/name,dst)
            import json
            for rel,expected in json.loads((local/'terra-sources.json').read_text()).items():
                check(digest(tree/rel)==expected,'Copy mismatch: '+rel)
        except BaseException:
            for old,dst in originals:os.replace(old,dst)
            for created in added:shutil.rmtree(created)
            raise
    print('Terra sources installed in the dedicated checkout. No boot image created.')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('--tree',type=Path,required=True)
    a.add_argument('--ota',type=Path,required=True)
    a.add_argument('--frontend',type=Path,default=ROOT/'bin/terra-rescue')
    args=a.parse_args()
    install(args.tree.resolve(),args.ota.resolve(),args.frontend.resolve())

