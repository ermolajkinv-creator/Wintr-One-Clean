"""Pack nonzero 64 KiB blocks of a freshly formatted 3 GiB ext4 disk."""
import errno
import gzip
import os
import struct

BLOCK = 65536
with open("data.raw", "rb", buffering=0) as source:
    if os.fstat(source.fileno()).st_size != 3 * 1024**3:
        raise ValueError("Expected a 3 GiB disk")
    source.seek(1024 + 56)
    if source.read(2) != b"\x53\xef":
        raise ValueError("Expected ext4")
    source.seek(0)
    with gzip.GzipFile("userdata.blocks.gz", "wb", mtime=0) as dest:
        while True:
            try:
                offset = os.lseek(source.fileno(), source.tell(), os.SEEK_DATA)
            except OSError as error:
                if error.errno == errno.ENXIO:
                    break
                raise
            index = offset // BLOCK
            source.seek(index * BLOCK)
            data = source.read(BLOCK)
            if len(data) != BLOCK:
                raise ValueError("Incomplete block")
            if data.strip(b"\0"):
                dest.write(struct.pack(">I", index) + data)
        dest.write(struct.pack(">I", 0xFFFFFFFF))
