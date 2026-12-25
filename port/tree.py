#!/usr/bin/env python3
"""Check platform inputs before editing the dedicated checkout."""
import subprocess, sys
from pathlib import Path
import xml.etree.ElementTree as ET
from prepare import ROOT, PINS, REC, source, check
MANIFEST = '57c0eb5f6bba9474940d4009cb54388af89ad716'

def verify(tree):
    pins = ET.parse(ROOT/'port/terra.xml').getroot()
    for path, digest in [('.repo/manifests', MANIFEST)] + [
            (p.attrib['path'],p.attrib['revision']) for p in pins]:
        checkout = tree/path
        rev = subprocess.check_output(['git','-C',str(checkout),'rev-parse','HEAD'],text=True).strip()
        check(rev==digest, f'Wrong checkout: {path} (expected {digest})')
        if path != '.repo/manifests':
            changes = subprocess.check_output(['git','-C',str(checkout),'status','--porcelain'])
            check(not changes,f'Unexpected local changes in {path}')
    check((tree/'device/xiaomi').is_dir(), 'Missing device parent directory')
    for f in ('device/lineage/sepolicy/libperfmgr/sepolicy.mk',
              'device/mediatek/sepolicy_vndr/SEPolicy.mk','build/envsetup.sh',
              'vendor/twrp/config/common.mk','system/vold/Decrypt.h'):
        check((tree/f).is_file(),'Missing build dependency '+f)
    source(tree)
    subprocess.run([sys.executable,'-B',str(ROOT/'fox/tests/upstream_contract.py'),str(tree/REC)],check=True)
    print('Verified OrangeFox manifest, source hooks and device policy checkouts.')

if __name__=='__main__':
    verify(Path(sys.argv[1]).resolve())
