#!/usr/bin/env bash
# Run offline. Use a throwaway copy so even the screenshot tests leave the checkout clean.
set -euo pipefail
cd "$(dirname "$0")/.."
sha256sum --check port/frontend.sha256
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
cp -R app avb device_tests fox host_tests owner_tests slot_tests ui_tests fonts font.py "$work"/
python3 -B - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
import struct
for directory in ['pack','port','fox/tests','mtk','storage_tests']:
    for path in Path(directory).rglob('*.py'):
        compile(path.read_bytes(), str(path), 'exec')
for path in Path('port').glob('*.xml'):
    ET.parse(path)
e = Path('bin/terra-rescue').read_bytes()
assert e[:6] == b'\x7fELF\x02\x01' and struct.unpack_from('<H', e, 18)[0] == 183
assert b'/system/bin/terra-rescue' in Path('app/fox_protocol.h').read_bytes()
print("ARM64 frontend and port files OK")
PY
cd "$work"
for suite in device_tests slot_tests owner_tests host_tests; do
    bash "$suite/run.sh"
done
bash fox/test.sh
mkdir -p gen
python3 -B font.py fonts/TerraFont-Variable.ttf
bash ui_tests/run.sh
echo 'Host checks complete. Device authentication has not been run.'
