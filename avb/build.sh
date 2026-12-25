#!/bin/bash
# Called from the project root (or by absolute path). Keep the caller's cwd
# for relative compiler paths and sysroots. Link out/libtrust.a after app/*.c.
set -euo pipefail
dir=$(cd "$(dirname "$0")" && pwd)
cc=${1:-cc}
if (( $# )); then shift; fi
lib="$dir/upstream/libavb"
out="$dir/../out"
mkdir -p "$out"
tmp=$(mktemp -d "$dir/.objects.XXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
archiver=${AR:-}
if [[ -z "$archiver" ]]; then
    archiver="$(dirname "$(command -v "$cc")")/llvm-ar"
    if [[ ! -x "$archiver" ]]; then archiver=$(command -v llvm-ar || command -v ar); fi
fi
flags=()
for arg in "$@"; do
    case "$arg" in
        -pie|-Wl,*|-l*|-L*) ;; # link-only options
        *) flags+=("$arg") ;;
    esac
done
(cd "$dir" && sha256sum --quiet -c upstream.sha256)
objects=()
for file in "$dir/trust.c" "$lib"/*.c "$lib/crypto"/*.c; do
    obj="$tmp/$(basename "${file%.c}").o"
    allow=()
    if [[ "$file" != "$dir/trust.c" ]]; then allow=(-Wno-unused-parameter); fi
    "$cc" "${flags[@]}" "${allow[@]}" -DAVB_COMPILATION -I"$lib" -I"$lib/crypto" -c "$file" -o "$obj"
    objects+=("$obj")
done
"$archiver" rcsD "$tmp/libtrust.a" "${objects[@]}"
mv "$tmp/libtrust.a" "$out/libtrust.a"
