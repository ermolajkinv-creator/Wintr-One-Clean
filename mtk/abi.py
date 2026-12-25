"""Read-only ELF metadata checks for local MediaTek vendor inputs. Linux host."""
import os
import re
import subprocess


def require(ok, message):
    if not ok:
        raise ValueError(message)


def elf(data, name):
    require(data[:6] == b'\x7fELF\x02\x01' and data[16:20] == b'\x03\x00\xb7\x00',
            f'expected arm64 little-endian ET_DYN: {name}')
    with os.fdopen(os.memfd_create('terra-abi'), 'wb') as tmp:
        tmp.write(data)
        tmp.flush()
        fd = tmp.fileno()
        text = subprocess.check_output(
            ['readelf', '--wide', '--dynamic', '--dyn-syms', f'/proc/self/fd/{fd}'],
            pass_fds=(fd,), env=dict(os.environ, LC_ALL='C'), encoding='utf-8')
    needed = re.findall(r'\(NEEDED\).*?\[(.*?)\]', text)
    sonames = re.findall(r'\(SONAME\).*?\[(.*?)\]', text)
    require(not sonames or sonames == [os.path.basename(name)], f'bad SONAME: {name}')
    require(not re.search(r'\((?:RPATH|RUNPATH|TEXTREL)\)', text), f'unexpected dynamic path or relocation: {name}')
    require(len(needed) == len(set(needed)), f'duplicate dependency: {name}')
    requires, provides = set(), set()
    for line in text.splitlines():
        # GNU readelf may call Bionic IFUNCs "<OS specific>: 10".
        bits = re.sub(r'<OS specific>:\s*10\b', 'IFUNC', line).split()
        if len(bits) < 8 or not re.fullmatch(r'\d+:', bits[0]):
            continue
        sym = bits[7]
        if bits[6] == 'UND':
            if bits[4] == 'GLOBAL':
                requires.add(sym)
        elif bits[4] in ('GLOBAL', 'WEAK') and bits[5] in ('DEFAULT', 'PROTECTED'):
            provides.add(sym.replace('@@', '@'))
            if '@@' in sym:
                provides.add(sym.split('@')[0])
    require(provides or requires, f'no dynamic symbols found: {name}')
    return sorted(needed), requires, provides

