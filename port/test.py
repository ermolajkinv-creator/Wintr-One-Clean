#!/usr/bin/env python3
"""Exercise the installer on scratch copies of upstream inputs. No device I/O."""
import argparse, os, shutil, tempfile
from pathlib import Path
from prepare import PINS, DEVICE, REC, ROOT, source, check, digest, patch
from install import install
from check_image import verify

def must_fail(callback,*args):
    try:callback(*args)
    except ValueError:return
    raise AssertionError('Should have rejected this fixture')

def test(args,tree):
    source(args.tree)
    for name in [REC/f for f in PINS]+[Path('build/make/core/Makefile')]:
        (tree/name).parent.mkdir(parents=True,exist_ok=True)
        shutil.copy2(args.tree/name,tree/name)
    (tree/DEVICE.parent).mkdir(parents=True)
    file=tree/REC/'twrp.cpp'
    save=file.read_bytes()
    file.write_bytes(save+b'\n')
    must_fail(source,tree)
    file.write_bytes(save)
    install(tree,args.ota,ROOT/'bin/terra-rescue')
    check('terra_fox_session_allowed()' in file.read_text(),'no session guard')
    check(file.read_text().index('terra_manual_boot = argc')<file.read_text().index('startup.parse('),'late manual check')
    check((tree/REC/'data.cpp').read_text().count('terra_fox_persist_checked(')==1,'persist guard')
    check('terra/host.cpp terra/terra_fox.cpp terra/device.c' in (tree/REC/'Android.mk').read_text(),'missing build inputs')
    device=tree/DEVICE
    fstab=(device/'inputs/recovery.fstab').read_text().splitlines()
    for part in ('/data','/metadata','/persist'):
        line,=(s for s in fstab if len(s.split())>=5 and s.split()[1]==part)
        check('formattable' not in line,'unexpected format flag')
    for name in ['recovery/root/init.recovery.mt6785.rc','inputs/kernel','inputs/dtb/board.dtb',
                 'recovery/root/system/bin/terra-rescue','mtk-local/recovery/root/init.recovery.terra_mtk.rc']:
        check((device/name).is_file(),name)
    check((device/'recovery/root/system/bin/terra-rescue').read_bytes()==(ROOT/'bin/terra-rescue').read_bytes(),'different frontend')
    rc=(device/'recovery/root/init.recovery.mt6785.rc').read_text()
    check(rc.count('mkdir /mnt/staging 0700 root root')==1,'staging permissions')
    check(rc.count('symlink /persist /mnt/vendor/persist')==1,'missing TEE persist alias')
    for p in (device/'mtk-local/recovery/root').rglob('*'):
        if p.is_dir():check(p.stat().st_mode&0o005==0o005,'vendor directory not traversable')
    must_fail(install,tree,args.ota,ROOT/'bin/terra-rescue')
    if args.old_boot:
        must_fail(verify,tree,args.old_boot,tree/'staging','avbroot')
    print('PASS: pinned OrangeFox inputs, manual startup, app-lock callback, device assets, FBE fstab, no overwrite, stale image refusal.')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    for k in ('tree','ota'):a.add_argument('--'+k,type=Path,required=True)
    a.add_argument('--old-boot',type=Path,required=True)
    args=a.parse_args()
    with tempfile.TemporaryDirectory() as tmp:test(args,Path(tmp).resolve())

