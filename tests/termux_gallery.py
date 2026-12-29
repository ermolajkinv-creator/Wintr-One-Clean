"""Simulate local ADB with a private test tree and run the actual transfer script."""
import os
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
script = root / 'app/src/main/assets/localmind/gallery-termux.sh'
with tempfile.TemporaryDirectory() as tmp:
    sd = Path(tmp)
    adb = sd / 'adb'
    adb.write_text("""#!/bin/bash
set -eu
case "$*" in
    "pair 127.0.0.1:31001") read -r code; test "$code" = 123456 ;;
    "connect 127.0.0.1:37899"|"-s 127.0.0.1:37899 get-state") exit 0 ;;
    "-s 127.0.0.1:37899 shell -T sh") sed "s@/sdcard@$MOCK_PHONE@g" | bash ;;
    *) echo "Unexpected command" >&2; exit 2 ;;
esac
""")
    adb.chmod(0o700)
    env = dict(os.environ, PATH=tmp+os.pathsep+os.environ['PATH'], MOCK_PHONE=tmp)

    def transfer(user_input='\n37899\n', ok=True):
        result = subprocess.run(['bash', str(script)], input=user_input, text=True,
                                capture_output=True, env=env)
        assert (result.returncode == 0) == ok, (result.stdout, result.stderr)
        return result.stdout

    transfer('invalid\n', ok=False)
    transfer(ok=False)
    models = {
        "com.google.ai.edge.gallery/files/A B/m.gguf": b'first',
        "com.google.ai.edge.gallery/files/other/m.gguf": b'second',
        "com.google.aiedge.gallery/files/a\n'b/2.litertlm": b'fourth',
        "com.google.aiedge.gallery/files/sub/model.task": b'skip',
        "another/files/secret.gguf": b'skip',
    }
    for path, data in models.items():
        name = sd / 'Android/data' / path
        name.parent.mkdir(parents=True, exist_ok=True)
        name.write_bytes(data)
    transfer('31001\n123456\n37899\n')
    assert transfer().count('Уже есть') == 3
    folder = sd / 'Download/LocalMind'
    assert sorted(p.read_bytes() for p in folder.rglob('*') if p.is_file()) == [b'first', b'fourth', b'second']
    first = next(iter(models))
    (folder / first).write_bytes(b'different')
    transfer(ok=False)
    assert (folder / first).read_bytes() == b'different'
    assert all((sd / 'Android/data' / path).read_bytes() == data for path, data in models.items())
    print('PASS pairing, reconnect, both package IDs, repeated run, collisions, spaces, missing files, originals')
