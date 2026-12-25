#!/bin/bash
set -euo pipefail
ulimit -c 0
cd "$(dirname "$0")/.."
temp="$(mktemp -d "$PWD/host_tests/terra-host-XXXXXX")"
trap 'python3 -c "import shutil,sys;shutil.rmtree(sys.argv[1])" "$temp"' EXIT
export TMPDIR="$temp"
g++ -std=c++17 -Wall -Wextra -Werror -fno-exceptions -fno-rtti -O2 \
    -Iapp -Ihost_tests/include host_tests/host_test.cpp -o "$temp/mock"
"$temp/mock"
if [[ -v NDK_ROOT_OVERRIDE && -v ORANGEFOX_TREE ]]; then
    if [[ ! -f "$ORANGEFOX_TREE/gui/include/gui/placement.h" ]]; then
        mkdir -p "$temp/gui"
        git -C "$ORANGEFOX_TREE" show 39d5a53cea572de18dbbfe0de0e19081287e4d20:gui/include/gui/placement.h >"$temp/gui/placement.h"
    fi
    "$NDK_ROOT_OVERRIDE/bin/clang" -x c++ --target=aarch64-linux-android31 \
        -std=c++17 -Wall -Wextra -Werror -fno-exceptions -fno-rtti \
        -O2 -D_FORTIFY_SOURCE=2 -Iapp -I"$ORANGEFOX_TREE/minuitwrp/include" \
        -I"$ORANGEFOX_TREE/gui/include" -I"$temp" -fsyntax-only fox/host.cpp
    echo "PASS: arm64 API31 syntax with OrangeFox minuitwrp"
fi
