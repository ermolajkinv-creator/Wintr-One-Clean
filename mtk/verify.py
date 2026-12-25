#!/usr/bin/env python3
"""Check staged MediaTek inputs and optionally inspect a built, unpacked recovery ramdisk."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import re
import stat
import sys
import xml.etree.ElementTree as ET
from abi import elf, require

HERE = Path(__file__).resolve().parent
LOCK = json.loads((HERE / 'inputs.json').read_text())
STAGE = 'recovery/root/'
RC = 'init.recovery.terra_mtk.rc'
XML = 'vendor/etc/vintf/manifest/terra-mtk-auth.xml'
MAKE = 'mtk-vendor.mk'
CONFIG = {
    ".gitignore": "cdbcae15105d6b781e620813c79c7e868740d4e9cc53ce6f5fcbbc12387adf4b",
    "fstab.reference": "b95b7071f5fe3995a16845d3fe50fbdde042870744963a6212e58bab3765bcb8",
    "mtk-vendor.mk": "505cf78c88ac8332887e7b148fe6df872d2a232a4bd049420d08053207945681",
    "recovery/root/init.recovery.terra_mtk.rc": "5eb2adcf613683dbd66ec95b0883b6936b467a42371f7947d0f8f9ace360f782",
    "recovery/root/vendor/etc/vintf/manifest/terra-mtk-auth.xml": "d12300d3209fb14485a316c137f685299d8ab7081c3cefaa9262088f4bc6f2b9"
}
NAMES = {'vendor.keymaster-4-1-beanpod', 'vendor.gatekeeper-1-0', 'teei_daemon'}

def dest(name):
    parts = Path(name).parts
    require(not Path(name).is_absolute() and '..' not in parts, f'bad path: {name}')
    if name.startswith(('bin/', 'thh/ta/', 'lib64/hw/')):
        return 'vendor/' + name
    if name.startswith('lib64/'):
        return 'vendor/lib64/terra_auth/' + parts[-1]
    return None

def regular(p):
    require(stat.S_ISREG(p.lstat().st_mode), f'not a regular file: {p}')

def file(root, rel):
    p = root / rel
    require(p.resolve() == p, f'unexpected symlink: {rel}')
    regular(p)
    return p

def checksum(p, digest):
    b = p.read_bytes()
    require(hashlib.sha256(b).hexdigest() == digest, f'changed input: {p.name}')
    return b

def closure(graph, targets):
    todo = list(targets)
    visited = set()
    while todo:
        n = todo.pop()
        if n not in visited:
            require(n in graph, f'missing dependency: {n}')
            visited.add(n)
            todo.extend(graph[n][0])
    return visited

def check_abi(root, links, built):
    graph = {}
    for key, spec in LOCK['files'].items():
        if 'needed' not in spec:
            continue
        rel = dest(key)
        st = file(root, rel)
        require(not key.startswith('bin/') or st.stat().st_mode & 0o111 == 0o111,
                f'missing executable mode: {rel}')
        info = elf(st.read_bytes(), key)
        require(info[0] == spec['needed'], f'unexpected dependencies: {rel}')
        require(st.name not in graph, f'duplicate library: {st.name}')
        graph[st.name] = info
    for name in LOCK['system']:
        provided = set()
        if built:
            p = file(root, 'system/lib64/' + name)
            _, _, provided = elf(p.read_bytes(), name)
        graph[name] = [], set(), provided
    # Gatekeeper loads the implementation and beanpod module via dlopen.
    seeds = [Path(p).name for p in LOCK['seeds']]
    require(set(graph) == closure(graph, seeds), 'disconnected dependency graph')
    missing = set()
    for seed in seeds:
        group = closure(graph, [seed])
        uses = set().union(*(graph[n][1] for n in group))
        defs = set().union(*(graph[n][2] for n in group))
        missing |= uses - defs
    if built:
        require(not missing, 'missing imported symbols: ' + ', '.join(sorted(missing)[:10]))
    else:
        require(sorted(missing) == links, 'unexpected imports from platform libraries')
    return len(missing)

def ramdisk(root):
    for rel in ('system/bin/linker64', 'system/bin/hwservicemanager', 'system/bin/keystore2',
                'system/bin/servicemanager'):
        p = file(root, rel)
        require(p.stat().st_mode & 0o111, f'not executable: {rel}')
    hw = file(root, 'init.recovery.mt6785.rc').read_text()
    require(len(re.findall(r'(?m)^\s*import\s+/init\.recovery\.terra_mtk\.rc\s*$', hw)) == 1, 'missing or repeated RC import')
    props = file(root, 'prop.default').read_text().splitlines()
    require([p for p in props if p.startswith('ro.hardware.gatekeeper=')] == ['ro.hardware.gatekeeper=beanpod'],
            'missing or conflicting Gatekeeper property')
    for rel in ('vendor/lib64/hw/gatekeeper.default.so','vendor/lib64/hw/libSoftGatekeeper.so',
                'system/lib64/hw/gatekeeper.default.so','system/lib64/hw/libSoftGatekeeper.so'):
        require(not os.path.lexists(root / rel), f'unwanted software/default HAL: {rel}')
    for folder in ('', 'system/etc/init', 'system/etc/init/hw', 'vendor/etc/init', 'odm/etc/init'):
        for rc in (root / folder).glob('*.rc'):
            if rc == root / RC:
                continue
            text = file(root, str(rc.relative_to(root))).read_text()
            names = set(re.findall(r'(?m)^\s*service\s+(\S+)', text))
            require(not names.intersection(NAMES) and
                    not re.search(r'(?m)^\s*(?:interface|service)\s+.*android\.hardware\.(?:gatekeeper|keymaster|security\.keymint)', text),
                    f'conflicting HAL definition in {rc.name}')
    for folder in ('vendor/etc/vintf', 'odm/etc/vintf'):
        for manifest in (root / folder).rglob('*.xml'):
            if manifest == root / XML or 'manifest' not in str(manifest.relative_to(root)):
                continue
            tree = ET.fromstring(file(root, str(manifest.relative_to(root))).read_bytes())
            for hal in tree.findall('hal'):
                require(hal.findtext('name') not in ('android.hardware.gatekeeper','android.hardware.keymaster',
                        'android.hardware.security.keymint'), f'conflicting HAL in {manifest.name}')
    fstab = file(root, 'system/etc/recovery.fstab').read_text()
    parts = {s.split()[1]:s.split() for s in fstab.splitlines() if not s.lstrip().startswith('#') and len(s.split())>=5}
    require(parts.get('/metadata', [])[0:3] == ['/dev/block/by-name/md_udc','/metadata','ext4'], 'wrong metadata mapping')
    data = parts.get('/data', [])
    require(data[:3] == ['/dev/block/by-name/userdata','/data','f2fs'] and 'inlinecrypt' in data[3].split(',') and
            {'fileencryption=aes-256-xts:aes-256-cts:v2+inlinecrypt_optimized','keydirectory=/metadata/vold/metadata_encryption'} <= set(data[4].split(',')),
            'missing or mismatched FBE settings')

def verify(directory, image=None):
    root = directory.absolute()
    require(root.resolve() == root and root.is_dir(), 'need a real local staging directory')
    expected = set(CONFIG)
    for k in LOCK['files']:
        if dest(k):
            expected.add(STAGE + dest(k))
    observed = set()
    for p in root.rglob('*'):
        require(not p.is_symlink(), f'unexpected symlink: {p}')
        if not p.is_dir():
            observed.add(str(p.relative_to(root)))
    require(expected == observed, 'unexpected local files: ' + str(sorted(expected ^ observed)[:5]))
    for k, digest in CONFIG.items():
        checksum(file(root, k), digest)
    tree = root / STAGE if image is None else image.absolute()
    require(tree.resolve() == tree and tree.is_dir(), 'invalid ramdisk root')
    for k, spec in LOCK['files'].items():
        path = dest(k)
        if path:
            checksum(file(tree, path), spec['sha256'])
    for k, digest in CONFIG.items():
        if k.startswith(STAGE):
            checksum(file(tree, k[len(STAGE):]), digest)
    links = json.loads((HERE / 'imports.json').read_text())
    count = check_abi(tree, links, image is not None)
    if image is not None:
        ramdisk(tree)
    print(f'PASS: 29 arm64 ELFs, 30 TEE resources, {count} platform imports pending ramdisk verification')

if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory',type=Path)
    p.add_argument('--ramdisk',type=Path)
    a = p.parse_args()
    try:
        verify(a.directory, a.ramdisk)
    except (OSError, ValueError, ET.ParseError) as e:
        sys.exit(f'verify: {e}')

