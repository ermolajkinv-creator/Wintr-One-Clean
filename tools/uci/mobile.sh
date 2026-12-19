# Sourced by tools/engines.sh from the build directory.
# Portable ARMv8-A (Android 9+) with embedded networks where applicable.
mobile_source() {
    local repo="$1" tag="$2" checksum="$3" folder="${1#*/}"
    download "https://codeload.github.com/$repo/tar.gz/refs/tags/$tag" "$folder.tgz" "$checksum"
    mkdir -p "$folder"
    tar -xzf "$folder.tgz" --strip-components=1 -C "$folder"
}
mobile_source Luecx/Koivisto v9.0 6528e2607729c18efbb83406884a1a09ae36004c88816dc4dede5bcb0d7d762d
mkdir -p Koivisto/networks
download https://raw.githubusercontent.com/Luecx/KoivistoNetworks/8cae81230c6bf36733a292ee7633602dfbbe9c49/default.net \
    Koivisto/networks/default.net cbca457c7e0f1cb9b2ff9a84c2e733479aafed3349cc44eac4fa0dd6af17dab7
mobile_source AndyGrant/Ethereal v14.00 ca2c578810b0dc9d19543806df1a5482d334f53f960a3192042cb8722953a528
mobile_source TerjeKir/weiss v2.0 ddcd263e493987bd7408a5267bc708f667142e5a3f47b0912cd122f2be643a98
mobile_source Disservin/Smallbrain 7.0.0 21d7a27f6d11804b7a22c7fb198ac0465a9940ffde872c43c1f7f427466b0d3a

common=(-O3 -DNDEBUG -pthread -s -Wl,-z,max-page-size=16384 -static)
cc="$ndk/aarch64-linux-android28-clang"
cxx="$ndk/aarch64-linux-android28-clang++"
(
    cd Koivisto/src_files
    "$cxx" "${common[@]}" -std=c++17 -DMINOR_VERSION=0 -DMAJOR_VERSION=9 '-DEVALFILE="../networks/default.net"' \
        *.cpp syzygy/tbprobe.c -o "$work/libkoivisto.so"
)
(
    cd Ethereal/src
    # Public classical evaluation. No external network required.
    "$cc" "${common[@]}" -std=gnu11 -DUSE_POPCNT -DUSE_NNUE=0 \
        *.c pyrrhic/tbprobe.c -lm -o "$work/libethereal.so"
)
(
    cd weiss/src
    "$cc" "${common[@]}" -std=gnu11 *.c pyrrhic/tbprobe.c tuner/*.c query/*.c \
        noobprobe/*.c onlinesyzygy/*.c -lm -o "$work/libweiss.so"
)
(
    cd Smallbrain/src
    net=nn-dfb6dafd17fab88-380.nnue
    "$cxx" "${common[@]}" -std=c++17 "-DEVALFILE=\"$net\"" "-DNETWORK_NAME=\"$net\"" \
        *.cpp syzygy/Fathom/src/tbprobe.cpp tests/tests.cpp -o "$work/libsmallbrain.so"
)
install -m 755 lib{koivisto,ethereal,weiss,smallbrain}.so "$dest/"
