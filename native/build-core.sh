#!/usr/bin/env bash
# Linux x86_64 with GNU tar, bash, curl, pkg-config, make, binutils, Python 3.12 + pip
set -euo pipefail
src=$(cd "$(dirname "$0")" && pwd)
mkdir -p "${1:-work}"
cd "${1:-work}"
kit=$(realpath -m "${KIT_DIR:-$src/../third-party}")
mkdir -p tmp a/sys tc q b
export TMPDIR="$PWD/tmp"
if [ ! -e tc/bin/aarch64-buildroot-linux-musl-gcc ]; then
    curl -fsSL --retry 3 'https://toolchains.bootlin.com/downloads/releases/toolchains/aarch64/tarballs/aarch64--musl--stable-2025.08-1.tar.xz' -o tc.tar.xz
    echo 'defba831ffa1175236f137069333e21ed46d4d19feb5080a90cf248b6fc2cb08  tc.tar.xz' | sha256sum -c
    tar xf tc.tar.xz --strip-components=1 -C tc
    ./tc/relocate-sdk.sh
fi
if [[ ! -x q/configure ]];then
    if [[ -f "$kit/qemu-source.tar.xz" ]];then
        (cd "$kit";sha256sum --check "$src/kit.sha256")
        tar xf "$kit/qemu-source.tar.xz" -C q
    else
        curl -fsSL --retry 3 https://download.qemu.org/qemu-10.2.4.tar.xz -o q.tar.xz
        echo '821b545b92f165e57dddccac5077d76d4d436a226595b8813ad59306bbfd0746  q.tar.xz'|sha256sum -c
        tar xf q.tar.xz --strip-components=1 -C q
    fi
fi
while read -r sha name;do
    if [[ -f "$kit/sysroot/$name" ]];then cp "$kit/sysroot/$name" .
    else curl -fsSL --retry 3 "https://dl-cdn.alpinelinux.org/alpine/v3.22/main/aarch64/$name" -o "$name";fi
    echo "$sha  $name"|sha256sum -c
    tar xzf "$name" --warning=no-unknown-keyword -C a/sys usr/
done <"$src/alpine.sha256"
python3 -m pip install --target "$PWD/tools" --upgrade ninja==1.13.2 meson==1.9.1 pycotap==1.3.1 packaging==26.4
ln -sf "$(command -v pkg-config)" tools/bin/aarch64-buildroot-linux-musl-pkg-config
python3 "$src/patch-qemu.py" "$PWD/q"
source "$src/env.sh"
(cd b
"$W/q/configure" --cross-prefix="$CROSS" --cpu=aarch64 --target-list=aarch64-softmmu,x86_64-softmmu --static --disable-werror --disable-debug-info --without-default-features --enable-system --enable-kvm --enable-tcg --enable-vnc --enable-pixman --enable-fdt=internal --extra-cflags="-I$W/a/sys/usr/include -O2" --extra-ldflags="-L$W/a/sys/usr/lib -Wl,-z,max-page-size=65536" --disable-docs --disable-tools --python="$(which python3)"
ninja -j "${JOBS:-4}" qemu-system-x86_64 qemu-system-aarch64
)
bash "$src/prepare.sh" "$W"
mkdir -p $W/lib/arm64-v8a $W/fw/keymaps $W/ciwork;cp q/pc-bios/{bios-256k.bin,bios.bin,vgabios-stdvga.bin,vgabios.bin,kvmvapic.bin,linuxboot.bin,linuxboot_dma.bin,vgabios-virtio.bin,edk2-licenses.txt} fw
cp q/pc-bios/keymaps/en-us fw/keymaps
bzip2 -dc q/pc-bios/edk2-aarch64-code.fd.bz2 >fw/edk2-aarch64-code.fd
${CROSS}strip b/qemu-system-x86_64 -o lib/arm64-v8a/libpcvm.so
${CROSS}strip b/qemu-system-aarch64 -o lib/arm64-v8a/libarmvm.so
