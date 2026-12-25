#!/usr/bin/env python3
"""Offline input and rejection checks. No target execution, signing or device access."""
import argparse
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
import pack


def check(source):
    entries = pack.pinned_contents(source)
    lib = pack.pinned_crypto(entries)
    pack.need(pack.sha(lib) == pack.CRYPTO_SHA, "Reference mismatch")
    original = entries["system/lib64/libcrypto.so"]
    original.data = lib[:-1] + bytes([lib[-1] ^ 1])
    try:
        pack.pinned_crypto(entries)
    except ValueError:
        pass
    else:
        raise AssertionError("Changed library accepted")
    directory = Path(__file__).resolve().parent
    with TemporaryDirectory() as tmp:
        tmp = Path(tmp)

        def invoke(script, *args, ok=False):
            result = subprocess.run([sys.executable, "-B", script, *args], cwd=tmp,
                                    capture_output=True, text=True)
            pack.need((result.returncode == 0) == ok, "Unexpected result: " + result.stderr)

        invoke(directory / "pack.py", "prepare")
        pack.need(not any(tmp.iterdir()), "Library produced output")
        extract = directory.parent / "extract.py"
        wrong = tmp / "wrong.img"
        with wrong.open("xb") as f:
            f.truncate(pack.PART_SIZE)
        invoke(extract, wrong)
        target = tmp / "lib" / "libcrypto.so"
        pack.need(not target.parent.exists(), "Output on invalid input")
        target.parent.mkdir()
        target.symlink_to(wrong)
        invoke(extract, source)
        pack.need(target.is_symlink() and wrong.stat().st_size == pack.PART_SIZE,
                  "Output link was followed")
        target.unlink()
        target.write_bytes(b"occupied")
        invoke(extract, source)
        pack.need(target.read_bytes() == b"occupied", "Existing output overwritten")
        target.unlink()
        target.parent.rmdir()
        target.parent.symlink_to(tmp)
        invoke(extract, source)
        pack.need(not target.exists(), "Directory link was followed")
        target.parent.unlink()
        invoke(extract, source, ok=True)
        invoke(extract, source, ok=True)
        pack.need(target.read_bytes() == lib, "Library output mismatch")
    print("PASS: release pin, library pin, read-only module, symlinks, existing file and repeat run")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    check(parser.parse_args().source.resolve())
