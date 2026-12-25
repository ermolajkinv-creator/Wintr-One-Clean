#!/usr/bin/env bash
# Compile the bridge as Android ARM64 objects. This is not a recovery image build.
# Usage: host_tests/compile.sh /path/to/ndk /path/to/bootable/recovery /path/to/system/vold
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")/.."
if (( $# != 3 )); then
    echo "Usage: $0 NDK ORANGEFOX_RECOVERY ORANGEFOX_VOLD" >&2
    exit 2
fi
ndk=$(realpath "$1")
tree=$(realpath "$2")
vold=$(realpath "$3")
tool="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
if [[ ! -x "$tool/clang" ]]; then tool="$ndk/bin"; fi
[[ -x "$tool/clang" && -x "$tool/ld.lld" ]]
tmp="$(mktemp -d /dev/shm/terra-arm64-XXXXXX)"
trap 'python3 -c "import shutil,sys;shutil.rmtree(sys.argv[1])" "$tmp"' EXIT
export TMPDIR="$tmp"
rev=39d5a53cea572de18dbbfe0de0e19081287e4d20
vrev=2e185f26261ad02e08fa4694a8954518c4b3d863
# Verify actual headers against the pinned Git object IDs. A sparse checkout
# may lack placement.h on disk, but its blob must already be in the local repo.
export GIT_NO_LAZY_FETCH=1
check_header() {
    local base="$1" pin="$2" name="$3" actual="$4"
    local expected blob
    expected=$(git -C "$base" rev-parse "$pin:$name")
    blob=$(git hash-object --no-filters "$actual")
    if [[ "$expected" != "$blob" ]]; then
        echo "Header mismatch: $name" >&2
        exit 1
    fi
}
for h in partitions.hpp data.hpp gui/gui.h variables.h twrpApex.hpp twcommon.h \
    exclude.hpp infomanager.hpp progresstracking.hpp twrpinstall/include/tw_atomic.hpp \
    minuitwrp/include/minuitwrp/minui.h; do
    check_header "$tree" "$rev" "$h" "$tree/$h"
done
mkdir -p "$tmp/gui"
placement=gui/include/gui/placement.h
if [[ -f "$tree/$placement" ]]; then
    cp "$tree/$placement" "$tmp/gui/placement.h"
else
    git -C "$tree" show "$rev:$placement" >"$tmp/gui/placement.h"
fi
check_header "$tree" "$rev" "$placement" "$tmp/gui/placement.h"
check_header "$vold" "$vrev" fscrypt_policy.h "$vold/fscrypt_policy.h"
echo "Verified OrangeFox recovery headers @ $rev"
echo "Verified OrangeFox vold fscrypt_policy.h @ $vrev"
# libcutils, libbase and libziparchive are platform-only headers. None of their
# functions is used by these units. Never substitute Fox/FBE headers or symbols.
compat="$vold/cxx"
if [[ ! -d "$compat" ]]; then
    compat="$tmp/platform"
    mkdir -p "$compat"/{cutils,android-base,ziparchive}
    echo 'typedef uint32_t userid_t;' >"$compat/cutils/multiuser.h"
    : >"$compat/android-base/properties.h"
    : >"$compat/ziparchive/zip_archive.h"
fi
echo 'Indirect platform-only include shims: android-base/properties.h, ziparchive/zip_archive.h, cutils/multiuser.h'
"$tool/clang" --version | sed -n '1p'
common=(--target=aarch64-linux-android31 -Wall -Wextra -Werror -fPIC
    -fstack-protector-strong -ffunction-sections -fdata-sections -O2 -D_FORTIFY_SOURCE=2
    -Iapp -Ifox -I"$tree" -I"$tree/gui/include" -I"$tree/minuitwrp/include"
    -I"$tree/twrpinstall/include" -I"$vold" -I"$tmp" -I"$compat"
    -DOF_ADVANCED_SECURITY='"1"' -DTW_INCLUDE_CRYPTO -DUSE_FSCRYPT -DTW_INCLUDE_FBE
    -DTW_INCLUDE_FBE_METADATA_DECRYPT -DAB_OTA_UPDATER=1 -DPLATFORM_SDK_VERSION=36)
echo "Flags: ARM64 Android API 31, PLATFORM_SDK_VERSION=36, FBE + metadata, advanced security, no MTP"
objects=()
for file in fox/host.cpp fox/terra_fox.cpp app/device.c; do
    opts=(-x c++ -std=c++17 -fno-exceptions -fno-rtti)
    [[ "$file" != *.c ]] || opts=(-x c -std=c11)
    out="$tmp/$(basename "$file").o"
    "$tool/clang" "${common[@]}" "${opts[@]}" -c "$file" -o "$out"
    objects+=("$out")
    readelf -h "$out" >"$tmp/header"
    grep -Eq 'Type: +REL ' "$tmp/header"
    grep -Eq 'Machine: +AArch64' "$tmp/header"
    printf 'PASS: %-22s  ELF64 AArch64 REL  %6s bytes  object SHA-256 %s\n' \
        "$file" "$(stat -c %s "$out")" "$(sha256sum "$out" | cut -d' ' -f1)"
done
"$tool/ld.lld" -r "${objects[@]}" -o "$tmp/bridge.o"
nm -g "$tmp/bridge.o" >"$tmp/symbols"
for fn in terra_fox_session terra_fox_session_allowed terra_fox_owner_state \
          terra_fox_request_owner_unlock terra_fox_persist_checked device_manual; do
    grep -Eq " T $fn$" "$tmp/symbols"
done
if grep -Eq ' U (terra_fox_|device_)' "$tmp/symbols"; then
    echo 'Unexpected unresolved internal symbol' >&2
    exit 1
fi
# Check the actual guarded implementation was compiled, not the disabled stub.
nm -uC "$tmp/bridge.o" >"$tmp/imports"
for symbol in 'DataManager::GetStrValue' 'TWPartitionManager::Get_Users_List' \
    'TWPartitionManager::Is_Mounted_By_Path' 'gui_startPage' 'ev_init()' 'ev_exit()' \
    'gr_noclip()' 'gr_flip()' 'gr_fill(int, int, int, int)' 'posix_spawn' 'memfd_create'; do
    grep -Fq " U $symbol" "$tmp/imports"
done
echo 'PASS: relocatable link (-r), six internal C exports and enabled FBE GUI references.'
echo 'This check does not link platform libraries, run Android, boot a device or test authentication.'
echo 'Temporary NDK objects are discarded. Build the sources in the platform tree for its libc++ ABI.'
