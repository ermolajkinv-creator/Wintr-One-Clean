"""One deterministic token through all 42 layers. Linux, sparse files, no real weights."""
from pathlib import Path
import subprocess
import sys
import tempfile

import numpy as np
from convert import q4, tensors, tokenizer


def smoke(source, binary):
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "fixture.g4r"
        with path.open("wb") as stream:
            tokenizer(source, stream)
            for name, rows, cols in tensors():
                start = stream.tell()
                if rows == 1:
                    stream.write(np.ones(cols, dtype="<f4").tobytes())
                    continue
                stride = cols // 32 * 20
                if name == "embed_tokens.weight":
                    # Preserve the last prompt token via residuals, predict "OK".
                    for token, value in [(107, 1), (7676, 2)]:
                        stream.seek(start + token * stride)
                        stream.write(q4(np.full(cols, value, dtype="<f4")))
                stream.seek(start + rows * stride)
            stream.truncate()
        answer = subprocess.run(
            [binary, "answer", path, "1"], input="A",
            text=True, stdout=subprocess.PIPE, check=True
        ).stdout
        if answer != "OK":
            raise ValueError(f"Unexpected token {answer!r}")
        print("PASS: synthetic one-token generation")


if __name__ == "__main__":
    smoke(Path(sys.argv[1]), Path(sys.argv[2]).resolve())
