#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d "$PWD/.smoke.XXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
cxx=${CXX:-c++}
base=(-std=c++17 -Wall -Wextra -Werror -pthread)
fbe=(-DOF_ADVANCED_SECURITY=1 -DTW_HAS_MTP -DTW_INCLUDE_CRYPTO -DTW_INCLUDE_FBE -DTW_INCLUDE_FBE_METADATA_DECRYPT)
"$cxx" "${base[@]}" "${fbe[@]}" -I. -Itests/stubs tests/test.cpp terra_fox.cpp -Wl,--wrap=lstat -o "$tmp/check"
"$tmp/check"
# A build without recovery FBE must expose the same C ABI and refuse access.
echo '#include "terra_fox.h"
int main(void) {
    terra_fox_persist_checked(1);
    return terra_fox_session_allowed()!=0 || terra_fox_owner_state()!=-1 || terra_fox_request_owner_unlock()!=-1;
}' | "${CC:-cc}" -I. -x c -std=c11 -Werror -Wall -c -o "$tmp/abi.o" -
"$cxx" "${base[@]}" "$tmp/abi.o" terra_fox.cpp -o "$tmp/unsupported"
"$tmp/unsupported"
echo "C ABI and fail-closed configuration passed."

if (( $# == 2 )); then
    # Compile against the genuine OrangeFox headers. Only indirect Android
    # platform includes unused in this translation unit get empty host shims.
    mkdir -p "$tmp"/{android-base,ziparchive,cutils}
    : > "$tmp/android-base/properties.h"
    : > "$tmp/ziparchive/zip_archive.h"
    : > "$tmp/cutils/multiuser.h"
    "$cxx" "${base[@]}" "${fbe[@]}" -fsyntax-only -include linux/fscrypt.h \
        -I"$1" -I"$1/twrpinstall/include" -I"$2" -I"$tmp" terra_fox.cpp
    echo "OrangeFox recovery and vold header check passed."
elif (( $# != 0 )); then
    echo 'Usage: ./test.sh [absolute-recovery-tree absolute-vold-tree]' >&2
    exit 2
fi
