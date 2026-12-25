#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${NDK:=$PWD/ndk}"
: "${FONT:=$PWD/fonts/TerraFont-Variable.ttf}"
mkdir -p gen out
python3 -B font.py "$FONT"
FLAGS=(--target=aarch64-linux-android31 -std=c11 -O2 -Wall -Wextra -Werror -fstack-protector-strong -D_FORTIFY_SOURCE=2 -DTERRA_BOOT_TRUST -Igen -fPIE -pie -Wl,-z,now,-z,relro,-z,max-page-size=16384,--gc-sections,--build-id=sha1 -ffunction-sections -fdata-sections)
# Make libavb's __FILE__ diagnostics independent of the checkout path.
bash avb/build.sh "$NDK/bin/clang" "${FLAGS[@]}" "-fmacro-prefix-map=$(pwd -P)=/terra/recovery12"
"$NDK/bin/clang" "${FLAGS[@]}" app/*.c out/libtrust.a -Llib -lcrypto -lbinder_ndk -ldl -lm -lz -o out/terra-rescue
"$NDK/bin/llvm-strip" --strip-all out/terra-rescue
"$NDK/bin/clang" "${FLAGS[@]}" -DTERRA_ABI_CHECK -Wno-unused-function app/*.c out/libtrust.a -Llib -lcrypto -lbinder_ndk -ldl -lm -lz -o out/abi-check
sha256sum out/terra-rescue
