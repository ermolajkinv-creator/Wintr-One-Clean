"""Loopback-only bridge for a user-supplied Torch UCI program. Python 3.10+."""
import argparse
from pathlib import Path
import re
import socketserver
import subprocess
from threading import Thread

# Only forward the protocol subset used by the Wintr One chess screen.
ALLOWED = re.compile(rb"(?:uci|ucinewgame|isready|go depth (?:[1-9]|10|11)|"
                     rb"position startpos(?: moves(?: [a-h][1-8][a-h][1-8][qrbn]?)+)?)")


class Bridge(socketserver.StreamRequestHandler):
    timeout = 40

    def handle(self):
        with subprocess.Popen([self.server.program], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                              stderr=subprocess.DEVNULL) as engine:
            def output():
                try:
                    for line in engine.stdout:
                        self.connection.sendall(line)
                except OSError:
                    pass

            writer = Thread(target=output, daemon=True)
            writer.start()
            try:
                while True:
                    line = self.rfile.readline(65537)
                    if len(line) > 65536 or not line.endswith(b'\n'):
                        break
                    cmd = line.rstrip(b'\r\n')
                    if not ALLOWED.fullmatch(cmd):
                        break
                    engine.stdin.write(cmd + b'\n')
                    engine.stdin.flush()
            except OSError:
                pass
            finally:
                engine.kill()
                engine.wait()
                writer.join(timeout=1)


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('program', type=Path, help='Path to your own Torch UCI executable')
    cli.add_argument('--port', type=int, default=5000)
    args = cli.parse_args()
    with socketserver.TCPServer(('127.0.0.1', args.port), Bridge) as server:
        server.program = args.program.resolve(strict=True)
        print(f'Listening on 127.0.0.1:{server.server_address[1]}. Stop with Ctrl+C.', flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
