#!/usr/bin/env bash
# Offline against an existing dedicated platform tree except for sync / all.
# Never flashes a phone and does not create, obtain or upload signing credentials.
set -eo pipefail
kit="$(cd "$(dirname "$0")" && pwd -P)"
if [[ $# != 2 && $# != 3 ]]; then
    echo "Usage: $0 {all|sync|prepare|compile} TREE [TerraOS-1.5.zip]" >&2
    exit 2
fi
tree="$(realpath -m "$2")"
case "$tree" in /|"$kit"|"$kit"/*|*" "*) echo "Use a separate Android checkout outside the kit without spaces" >&2; exit 2;; esac
case "$1" in
  all|prepare)
    [[ $# == 3 && -f "$3" ]] || { echo 'Missing local TerraOS 1.5 OTA' >&2; exit 2; }
    ota="$(realpath "$3")"
    cd "$kit"
    sha256sum --check port/frontend.sha256
    python3 -B - "$ota" <<'PY'
from pathlib import Path
import sys
sys.path.insert(0,'port')
from prepare import OTA, digest, check
check(digest(Path(sys.argv[1])) in OTA,'Unknown OTA')
print('Known TerraOS input confirmed')
PY
    ;;
  compile|sync) [[ $# == 2 ]] || exit 2 ;;
  *) exit 2 ;;
esac
sync_sources() {
    command -v repo >/dev/null || { echo 'Install Android Repo first' >&2; exit 2; }
    mkdir -- "$tree"
    cd "$tree"
    repo init -u https://gitlab.com/OrangeFox/Manifest.git -b 57c0eb5f6bba9474940d4009cb54388af89ad716 --manifest-upstream-branch=refs/heads/fox_16.0 --depth=1
    mkdir -p .repo/local_manifests
    cp "$kit/port/terra.xml" .repo/local_manifests/terra.xml
    repo sync -c --no-tags --fail-fast -j4
    python3 -B "$kit/port/tree.py" "$tree"
}
prepare_tree() {
    python3 -B "$kit/port/tree.py" "$tree"
    python3 -B "$kit/port/install.py" --tree "$tree" --ota "$ota"
}
compile_platform() {
    cd "$tree"
    [[ -s device/xiaomi/rosemary/BoardConfig.mk && -s bootable/recovery/terra/host.cpp ]] || exit 2
    python3 -B "$kit/mtk/verify.py" "$tree/device/xiaomi/rosemary/mtk-local"
    # Preserve the return values of lunch / m. envsetup defines interactive
    # shell functions which may use unset vars or return nonzero while probing.
    export FOX_BUILD_DEVICE=rosemary
    unset OUT_DIR OUT_DIR_COMMON_BASE
    set +e
    source build/envsetup.sh || exit 1
    lunch twrp_rosemary-bp2a-user || exit 1
    m bootimage || exit 1
    set -eo pipefail
    output="$tree/out/target/product/rosemary"
    [[ -s "$output/boot.img" && -d "$output/recovery/root" ]] || exit 1
    python3 -B "$kit/mtk/verify.py" "$tree/device/xiaomi/rosemary/mtk-local" --ramdisk "$output/recovery/root"
    echo "Platform build at $output/boot.img. Development output only. No device test or signature approval."
    if [[ -n "$TERRA_AVB_BOOT_KEY" ]]; then
        python3 -B "$kit/port/check_image.py" --tree "$tree" --boot "$output/boot.img" --ramdisk "$output/recovery/root"
    fi
}
case "$1" in
    sync) sync_sources ;;
    prepare) prepare_tree ;;
    compile) compile_platform ;;
    all) sync_sources; prepare_tree; compile_platform ;;
esac
