import hashlib
import json
import random
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

import apk_delta as d


class DeltaTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = Path(tmp.name)
        self.old = root/"old.apk"
        self.new = root/"new.apk"
        self.delta = root/"test.zip"
        self.target = root/"out.apk"
        data = bytes(random.Random(15).getrandbits(8) for _ in range(25)) * 60  # short run
        rng = random.Random(72)
        noise = bytes(rng.getrandbits(8) for _ in range(65000))
        with zipfile.ZipFile(self.old, "w") as z:
            z.writestr("a", noise)
            z.writestr("b", data)
            z.writestr("c", noise, zipfile.ZIP_DEFLATED)
            z.writestr("classes.dex", b"before")
            z.comment = b"before"
        with zipfile.ZipFile(self.new, "w") as z:
            z.writestr("d", noise, zipfile.ZIP_DEFLATED)
            z.writestr("classes.dex", b"after" * 800)
            z.writestr("renamed", noise)
            z.writestr("empty", b"")
            z.comment = b"after"
        self.original = self.old.read_bytes()
        patched = patch.object(d, "BASE", hashlib.sha256(self.original).hexdigest())
        patched.start()
        self.addCleanup(patched.stop)
        d.create(self.old, self.new, self.delta)

    def test_roundtrip(self):
        d.apply(self.old, self.delta, self.target)
        self.assertEqual(self.new.read_bytes(), self.target.read_bytes())
        self.assertEqual(self.original, self.old.read_bytes())
        self.assertLess(self.delta.stat().st_size, 9000)

    def test_reject_overwrite(self):
        with self.assertRaises(FileExistsError):
            d.apply(self.old, self.delta, self.old)
        self.assertEqual(self.original, self.old.read_bytes())

    def test_reject_wrong_base(self):
        with self.assertRaisesRegex(ValueError, "1.21.0"):
            d.apply(self.new, self.delta, self.target)
        self.assertFalse(self.target.exists())

    def test_bad_patch(self):
        with zipfile.ZipFile(self.delta) as z:
            manifest = z.read("manifest.json")
            data = z.read("changes.bin")
        for damage in ("offset", "content", "digest", "size"):
            with self.subTest(damage=damage):
                m = json.loads(manifest)
                blob = data
                if damage == "offset":
                    m["ops"][1][0] = len(self.original)
                if damage == "content":
                    blob = bytes([data[0] ^ 16]) + data[1:]
                if damage == "digest":
                    m["sha256"] = "0"*64
                if damage == "size":
                    m["size"] += 1
                with zipfile.ZipFile(self.delta, "w") as z:
                    z.writestr("manifest.json", json.dumps(m))
                    z.writestr("changes.bin", blob)
                with self.assertRaises(ValueError):
                    d.apply(self.old, self.delta, self.target)
                self.assertFalse(self.target.exists())


if __name__ == "__main__":
    unittest.main()
