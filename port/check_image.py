#!/usr/bin/env python3
"""Offline release checks. No target execution, no unsigned-image fallback."""
import argparse, gzip, os, stat, subprocess, tempfile
from pathlib import Path
from prepare import DEVICE, ROOT, pack, digest, check

def verify(tree, boot, ramdisk, avbroot):
    d=tree/DEVICE
    check(boot.stat().st_size==67108864,'Wrong boot partition size')
    b=boot.read_bytes()
    check(b[-64:-60]==b'AVBf','Missing AVB footer')
    h,k,g,t=pack.sections(b[:int.from_bytes(b[-52:-44],'big')])
    check(k==(d/'inputs/kernel').read_bytes() and t==(d/'inputs/dtb/board.dtb').read_bytes(),'Kernel/DTB mismatch')
    cmd=h[64:576].split(b'\0')[0]+h[608:1632].split(b'\0')[0]
    check(b'permissive' not in cmd and b'disable_verity' not in cmd,'Unexpected kernel flags')
    contents=pack.archive(gzip.decompress(g))
    check('system/bin/terra-rescue' in contents and 'system/bin/recovery' in contents,'Missing native bridge')
    ui=contents['system/bin/terra-rescue']
    mode,uid=ui.fields[1:3]
    check(stat.S_ISREG(mode) and uid==0 and mode & stat.S_IXUSR and not mode & 0o6022,
          'Unsafe or non-executable frontend in ramdisk')
    check(pack.sha(ui.data)==(ROOT/'port/frontend.sha256').read_text().split()[0],'Unapproved frontend')
    check(contents['init.recovery.mt6785.rc'].data==(d/'recovery/root/init.recovery.mt6785.rc').read_bytes(),
          'Device init differs from prepared sources')
    check(b'/system/bin/terra-rescue' in contents['system/bin/recovery'].data,'Host absent')
    subprocess.run(['python3','-B',str(ROOT/'mtk/verify.py'),str(d/'mtk-local'),'--ramdisk',str(ramdisk)],check=True)
    for name in ['system/bin/recovery','system/bin/terra-rescue','system/etc/recovery.fstab','prop.default',
                 'init.rc','init.recovery.mt6785.rc','init.recovery.terra_mtk.rc','system/bin/keystore2',
                 'system/bin/servicemanager','system/bin/hwservicemanager','system/bin/update_engine_sideload']:
        check(name in contents and contents[name].data==(ramdisk/name).read_bytes(),'Staged file mismatch: '+name)
    check('system/etc/twrp.fstab' not in contents, 'Alternate fstab shadows checked recovery.fstab')
    origin=d/'mtk-local/recovery/root'
    for f in origin.rglob('*'):
        if f.is_file():
            name=f.relative_to(origin).as_posix()
            check(name in contents and contents[name].data==f.read_bytes(),'ROM input mismatch: '+name)
    # Verify a copy to avoid touching other images in the caller's directory.
    with tempfile.TemporaryDirectory() as tmp:
        img=Path(tmp)/'boot.img'
        img.write_bytes(b)
        pack.imagesig(argparse.Namespace(avbroot=avbroot,public_key=ROOT/'terra.avbpubkey'),img)
    print('Offline structural checks passed. Device boot, SELinux, Gatekeeper and FBE still require validation.')
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for arg in ('tree','boot','ramdisk'):p.add_argument('--'+arg,type=Path,required=True)
    p.add_argument('--avbroot',default='avbroot')
    a=p.parse_args()
    verify(a.tree.resolve(),a.boot.resolve(),a.ramdisk.resolve(),a.avbroot)

