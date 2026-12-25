#!/usr/bin/env python3
"""Stage local arm64 recovery authentication inputs from a pinned, complete TerraOS OTA."""
import argparse
import functools
import hashlib
import io
import os
from pathlib import Path
import re
import struct
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

from abi import require
from verify import HERE, LOCK, STAGE, RC, XML, MAKE, dest, regular, verify

sys.path.insert(0, str(HERE.parent))
from audit_ota import Img, off, one, pb

KNOWN = {
    'f44557b51dd6fcd7b35ed0a2214b3eaf7d5ceb6a67c6137a2ed294c64441e994': '1.5',
    '076aa004714e3adfbce6c2f51f70f7c9e1c5a2c0a4b286eee8ba6d48a88d8bb3': '1.5 / Recovery 1.1',
}
VENDOR = '7feac6f30b056bb08a9b69ca303c654fc22f8a601e715520a9a3547af5416143'

def inputs(src):
    # Parse only after matching the complete archive. No extraction of ZIP member paths.
    require(__debug__, 'run without Python -O')
    regular(src)
    with src.open('rb') as f:
        digest = hashlib.file_digest(f, 'sha256').hexdigest()
        require(digest in KNOWN, 'not a pinned TerraOS 1.5 ZIP')
        with zipfile.ZipFile(f) as z:
            f.seek(off(f, z.getinfo('payload.bin')))
            magic, version, ml, sl = struct.unpack('>4sQQI', f.read(24))
            require(magic == b'CrAU' and version == 2 and ml < 64 << 20, 'wrong payload')
            manifest = pb(f.read(ml))
            vendor, = (p for p in map(pb, manifest[13]) if one(p, 1) == b'vendor')
            info = pb(one(vendor, 7))
            require(one(info, 1) == 785780736 and one(info, 2).hex() == VENDOR, 'different vendor')
            class Image(Img):
                operation = functools.lru_cache(maxsize=24)(Img.operation.__wrapped__)
            img = Image(f, f.tell() + sl, vendor)
            result = {}
            try:
                for path, spec in LOCK['files'].items():
                    data = img.resolve(path)
                    require(len(data) == spec['bytes'] and hashlib.sha256(data).hexdigest() == spec['sha256'],
                            'vendor input mismatch: ' + path)
                    result[path] = data
            finally:
                Image.operation.cache_clear()
    return result

def service(text, name):
    lines = text.splitlines()
    begin, = (i for i, line in enumerate(lines) if line.startswith('service ' + name + ' '))
    selected = [lines[begin]]
    for line in lines[begin+1:]:
        if not line.startswith((' ', '\t')):
            break
        if not line.lstrip().startswith('#'):
            selected.append(line)
    require('    user system' in selected, f'bad service user {name}')
    if '    disabled' not in selected:
        selected.append('    disabled')
    selected.append('    setenv LD_LIBRARY_PATH /vendor/lib64/terra_auth:/vendor/lib64/hw:/system/lib64')
    return '\n'.join(selected)

def overlay(inputs):
    v = {k: b.decode() for k, b in inputs.items() if not dest(k)}
    props = dict(s.split('=', 1) for s in v['build.prop'].splitlines() if '=' in s and not s.startswith('#'))
    require(props['ro.hardware.gatekeeper'] == 'beanpod' and props['ro.vendor.mtk_microtrust_tee_support'] == '1',
            'wrong vendor properties')
    mt = v['etc/init/hw/init.mt6785.rc']
    require(mt.index('exec_start wait_for_keymaster') < mt.index('mount_all --late'), 'unexpected fs order')
    entries = [s for s in v['etc/fstab.mt6785'].splitlines()
               if len(s.split()) >= 5 and s.split()[1] in ('/metadata', '/data', '/mnt/vendor/persist')]
    require(len(entries) == 3, 'missing device fstab entries')
    # Reference only, not a second fstab and not a command to mount or format.
    yield 'fstab.reference', ('\n'.join(entries) + '\n').encode()
    oem = ET.fromstring(v['etc/vintf/manifest.xml'])
    fragment = ET.Element('manifest', version='1.0', type='device')
    for hal in oem.findall('hal'):
        if hal.findtext('name') in ('android.hardware.keymaster', 'android.hardware.gatekeeper'):
            fragment.append(hal)
    require(len(fragment) == 2, 'missing VINTF HALs')
    ET.indent(fragment)
    yield STAGE + XML, ET.tostring(fragment) + b'\n'
    teei = v['etc/init/microtrust.rc']
    # Preserve the vendor's exact TA arguments and service credentials, not the
    # full boot RC. In particular no data creation, provisioning or fake state.
    blocks = [
        service(teei, 'teei_daemon'),
        service(v['etc/init/android.hardware.keymaster@4.1-service.beanpod.rc'], 'vendor.keymaster-4-1-beanpod'),
        service(v['etc/init/android.hardware.gatekeeper@1.0-service.rc'], 'vendor.gatekeeper-1-0'),
    ]
    fs = teei.split('\non fs\n', 1)[1].split('\non ', 1)[0].splitlines()
    actions = ['on fs']
    devices = ('teei_client', 'teei_config', 'isee_tee0', 'tz_vfs', 'ut_keymaster', 'rpmb0',
               'mmcblk0rpmb', 'emmcrpmb0')
    for dev in devices:
        nodes = [s for s in fs if s.endswith(' /dev/' + dev) and s.lstrip().startswith(('chmod ', 'chown '))]
        require(len(nodes) == 2, f'unexpected OEM node: {dev}')
        # OEM shares this node with DRM. Recovery needs no world access.
        actions.extend(s.replace('chmod 0666 /dev/isee_tee0', 'chmod 0660 /dev/isee_tee0') for s in nodes)
    actions.append('    start teei_daemon')
    blocks += ['\n'.join(actions), '''# OrangeFox sets keymaster_ver after unmounting its temporary vendor.
on property:keymaster_ver=4.x && property:init.svc.teei_daemon=running && property:hwservicemanager.ready=true
    start vendor.keymaster-4-1-beanpod
    start vendor.gatekeeper-1-0''']
    yield STAGE + RC, ('\n\n'.join(blocks) + '\n').encode()
    yield MAKE, b'''# Include once from device/xiaomi/rosemary/device.mk.
# BoardConfig.mk stages this directory through TARGET_RECOVERY_DEVICE_DIRS.
PRODUCT_VENDOR_PROPERTIES += ro.hardware.gatekeeper=beanpod
PRODUCT_VENDOR_PROPERTIES += ro.vendor.mtk_microtrust_tee_support=1
'''
    yield '.gitignore', b'*\n'

def write(root, path, data):
    dst = root / path
    dst.parent.mkdir(mode=0o755, parents=True, exist_ok=True)
    with dst.open('xb') as f:
        f.write(data)
    dst.chmod(0o755 if path.startswith(STAGE + 'vendor/bin/') else 0o644)

def prepare(ota, output):
    output = output.absolute()
    parent = output.parent
    require(parent.is_dir() and parent.resolve() == parent and output.name == 'mtk-local',
            'choose a real, existing device directory followed by /mtk-local')
    # Allocate the output root exclusively. Leave no valid makefile until the
    # complete tree passes verification; never replace an existing directory.
    require(not os.path.lexists(output), 'destination already exists')
    data = inputs(ota)
    with tempfile.TemporaryDirectory(dir=parent, prefix='.terra-mtk-') as scratch:
        tmp = Path(scratch) / 'mtk-local'
        tmp.mkdir(mode=0o700)
        for k, b in data.items():
            dest_path = dest(k)
            if dest_path:
                write(tmp, STAGE + dest_path, b)
        for k, b in overlay(data):
            write(tmp, k, b)
        # Do not let a restrictive workstation umask prevent the system HAL UID
        # from traversing its vendor directories in the recovery ramdisk.
        for folder in (tmp / STAGE).rglob("*"):
            if folder.is_dir(): folder.chmod(0o755)
        (tmp / STAGE).chmod(0o755)
        verify(tmp)
        output.mkdir(mode=0o700)
        for child in sorted(tmp.iterdir(), key=lambda p: p.name == MAKE):
            child.rename(output / child.name)
    print(f'Verified local inputs in {output}')

if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--ota', type=Path, required=True)
    p.add_argument('--output', type=Path, required=True)
    a = p.parse_args()
    try:
        prepare(a.ota, a.output)
    except (OSError, ValueError) as e:
        sys.exit(f'prepare: {e}')

