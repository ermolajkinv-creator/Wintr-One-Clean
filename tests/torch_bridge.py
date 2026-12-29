"""Test the bridge with a local protocol fixture, without any real Torch files."""
from pathlib import Path
import tempfile
import socket
import subprocess
import sys
import os

engine = os.environ.get('RUSTFISH','Rustfish/target/release/rustfish')
with tempfile.TemporaryDirectory() as td:
    stub = Path(td)/'test-uci'
    stub.write_text("""#!/usr/bin/env python3
import sys
for row in sys.stdin:
    if row.strip()=='uci':
        print('id name Torch fixture')
        print('uciok',flush=True)
    if row.strip()=='isready':
        print('readyok',flush=True)
    if row.startswith('go depth '):
        print('info depth 1 score cp 35 pv e2e4')
        print('bestmove e2e4',flush=True)
""")
    stub.chmod(0o700)
    bridge=subprocess.Popen([sys.executable,'tools/torch_bridge.py',str(stub),'--port','0'],
                            stdout=subprocess.PIPE,text=True)
    try:
        log=bridge.stdout.readline()
        address=log.split()[2].rstrip('.')
        def ask(cmd):
            return subprocess.check_output([engine,'--engine','torch',address],
                                           input=cmd+'\n',text=True,timeout=10).strip()
        assert ask('probe')=='engineok torch'
        assert ask('think 1')=='bestmove e2e4'
        assert ask('think 1 e2e4')=='error|engine'  # fixture repeats the same move for black
        with socket.create_connection(('127.0.0.1',int(address.split(':')[1])),timeout=5) as conn:
            conn.sendall(b'setoption name Test value test\n')
            assert conn.recv(10)==b''
        print('PASS local UCI handshake, move, invalid move and command rejection')
    finally:
        bridge.terminate()
        bridge.wait()
