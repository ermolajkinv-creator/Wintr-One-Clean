#!/usr/bin/env python3
"""Exercise only local file preparation, declarations and symbol checks. Never run vendor code."""
import argparse
import gzip
import shutil
import sys
import hashlib
import tempfile
from pathlib import Path
import struct
import zipfile

from prepare import prepare, HERE, STAGE, LOCK, KNOWN, Img, one, off, pb
from verify import verify, ramdisk, check_abi, RC, dest
from abi import elf, require
sys.path.insert(0, str(HERE.parent / 'pack'))
import pack


def rejects(fn, *args):
    try:
        fn(*args)
    except (ValueError, OSError):
        return
    raise AssertionError(f'negative test passed: {fn.__name__}')


def reference(path, root):
    # Reuse only the five platform libraries for an ABI fixture in a temp dir.
    with path.open('rb') as f:
        require(hashlib.file_digest(f, 'sha256').hexdigest() in KNOWN, 'unapproved OTA')
        with zipfile.ZipFile(f) as z:
            f.seek(off(f, z.getinfo('payload.bin')))
            _, _, ml, sl = struct.unpack('>4sQQI', f.read(24))
            parts = {one(p, 1).decode(): p for p in map(pb, pb(f.read(ml))[13])}
            base = f.tell() + sl
            boot = Img(f, base, parts['boot'])
            sysimg = Img(f, base, parts['system'])
            size = boot.blocks * 4096
            raw = b''.join(boot.read(i, min(size-i, 1 << 20)) for i in range(0, size, 1 << 20))
            offset = int.from_bytes(raw[-52:-44], 'big')
            archive = pack.archive(gzip.decompress(pack.sections(raw[:offset])[2]))
            for name in LOCK['system']:
                key = 'system/lib64/' + name
                src = archive[key].data if key in archive else sysimg.resolve(key)
                (root / key).parent.mkdir(parents=True, exist_ok=True)
                (root / key).write_bytes(src)
            Img.operation.cache_clear()
            return archive['system/etc/recovery.fstab'].data


def test(ota, tmp):
    output = tmp / 'mtk-local'
    bad = tmp / 'invalid.zip'
    bad.write_bytes(b'wrong input')
    rejects(prepare, bad, output)
    require(not output.exists(), 'bad input generated output')
    output.symlink_to(tmp)
    rejects(prepare, ota, output)
    output.unlink()
    prepare(ota, output)
    rejects(prepare, ota, output)
    rc = output / STAGE / RC
    original = rc.read_bytes()
    require(b' /data/' not in original and b'0666' not in original, 'unwanted action')
    rc.write_bytes(original + b'changed')
    rejects(verify, output)
    rc.write_bytes(original)
    service = output / STAGE / dest(LOCK['seeds'][0])
    body = service.read_bytes()
    rejects(elf, body[:4], service.name)
    service.unlink()
    service.symlink_to(bad)
    rejects(verify, output)
    service.unlink()
    service.write_bytes(body)
    service.chmod(0o755)
    verify(output)
    print('PASS: rejected unpinned OTA, existing output, symlink, changed rc and invalid architecture')
    # Structural fixture only. Use real reference platform ABI and fstab. Empty
    # marker files model build outputs for presence/collision checks only.
    root = tmp / 'fixture'
    shutil.copytree(output / STAGE, root)
    fstab = reference(ota, root)
    (root / 'system/etc').mkdir()
    (root / 'system/etc/recovery.fstab').write_bytes(fstab)
    (root / 'system/bin').mkdir()
    for name in ('linker64', 'hwservicemanager', 'servicemanager', 'keystore2'):
        (root / 'system/bin' / name).touch(mode=0o755)
    (root / 'init.recovery.mt6785.rc').write_text('import /' + RC + '\n')
    (root / 'prop.default').write_text('ro.hardware.gatekeeper=beanpod\n')
    verify(output, root)
    extra = root / 'init.recovery.conflict.rc'
    extra.write_text('service teei_daemon /vendor/bin/duplicate\n')
    rejects(ramdisk, root)
    extra.unlink()
    (root / 'vendor/lib64/hw/gatekeeper.default.so').symlink_to('libSoftGatekeeper.so')
    rejects(ramdisk, root)
    (root / 'system/lib64/libvndksupport.so').unlink()
    rejects(check_abi, root, [], True)
    print('PASS: reference ABI and fstab, service collision, missing library and software default rejection')


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--ota', type=Path, required=True)
    opt = p.parse_args()
    with tempfile.TemporaryDirectory() as temp:
        test(opt.ota, Path(temp))

