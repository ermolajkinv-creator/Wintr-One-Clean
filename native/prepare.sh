set -eu
dest=$1
src=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$dest"/{lib/arm64-v8a,fw/keymaps}
as --32 "$src/check.S" -o "$dest/check.o"
ld -m elf_i386 --oformat binary -Ttext 0x7c00 "$dest/check.o" -o "$dest/fw/check.img"
truncate -s 1M "$dest/fw/check.img"
"${CROSS}gcc" -O2 -Wl,-z,max-page-size=65536 -static-pie -s "$src/guard.c" -o "$dest/lib/arm64-v8a/libguard.so"
