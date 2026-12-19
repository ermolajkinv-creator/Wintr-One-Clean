"""Exercise the same Rustfish partner requests used by the Android bridge.

Set RUSTFISH to a host binary next to executable lib<name>.so files or wrappers.
UCI_ENGINES optionally supplies a comma-separated subset to check.
"""
import os
from pathlib import Path
import subprocess

root = Path(__file__).resolve().parents[1]
rustfish = os.getenv('RUSTFISH', str(root / 'Rustfish/target/release/rustfish'))
engines = os.getenv('UCI_ENGINES', 'koivisto,ethereal,weiss,smallbrain').split(',')
game = 'e2e4 c7c5 f1c4 e7e5 d1f3 b7b5 f3f7'


def request(command, engine=None):
    args = [rustfish]
    if engine:
        args += ['--engine', engine, '']
    return subprocess.check_output(
        args, input=command + '\nquit\n', text=True, timeout=90
    ).strip()


legal = request('position startpos moves e2e4\nsnapshot').split('|')[3].split()
assert len(legal) == 20
for name in engines:
    assert request('probe', name) == 'engineok ' + name, name
    for level in range(1, 9):
        reply = request(f'think {level} e2e4', name).split()
        assert len(reply) >= 2 and reply[0] == 'bestmove' and reply[1] in legal, (name, level, reply)
    for mode in (3, 4):
        rows = request(f'review {mode} {game}', name).splitlines()
        assert rows[-1] == 'done|7', (name, mode, rows)
    print('PASS', name, 'probe, eight levels, quick and deep review')
