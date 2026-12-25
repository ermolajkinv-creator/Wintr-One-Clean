#!/usr/bin/env python3
"""Extract the pinned link dependency from the release boot or a local TerraOS 1.5 ZIP."""
import argparse
import os
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parent / "pack"))
import pack


def extract(source):
    if source.suffix.lower() == ".zip":
        sys.path.insert(0, str(Path(__file__).resolve().parent / "port"))
        from prepare import boot
        lib = pack.pinned_crypto(boot(source)[2])
    else:
        lib = pack.pinned_crypto(pack.pinned_contents(source))
    dest = Path("lib")
    dest.mkdir(mode=0o700, exist_ok=True)
    directory = os.open(dest, os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        # Never overwrite an existing file or follow a local link into another tree.
        name = "libcrypto.so"
        try:
            fd = os.open(name, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600, dir_fd=directory)
        except FileExistsError:
            import stat
            info = os.stat(name, dir_fd=directory, follow_symlinks=False)
            pack.need(stat.S_ISREG(info.st_mode) and info.st_size == len(lib),
                      "Existing lib/libcrypto.so is not the expected file")
            with os.fdopen(os.open(name, os.O_RDONLY | os.O_NOFOLLOW, dir_fd=directory), "rb") as f:
                pack.need(f.read(len(lib)+1) == lib, "Existing lib/libcrypto.so differs")
        else:
            with os.fdopen(fd, "wb") as f:
                f.write(lib)
    finally:
        os.close(directory)
    print("Pinned recovery crypto library", pack.sha(lib))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("boot", type=Path)
    try:
        extract(parser.parse_args().boot)
    except (OSError, ValueError, KeyError) as error:
        sys.exit("STOP " + str(error))
