# Sourced by tools/engines.sh in a private build directory.
# Android ARM64, Rust 1.100.1 and NDK r28c. Build each engine as its own process.
patches="$scripts/uci"
download https://codeload.github.com/jhonnold/berserk/tar.gz/refs/tags/14 berserk.tgz 3031835f691cf6f42e31c4f385563ac44649ca1dc44e0b86459de8ebef9e1b2d
tar xzf berserk.tgz
net=berserk-9b84c340af7e.nn
download "https://github.com/jhonnold/berserk-networks/releases/download/networks/$net" "berserk-14/src/$net" 9b84c340af7e45f6e07f0046235ccb327f4ae0840c8ee2c4b97b99121e5c5084
(
    cd berserk-14/src
    "$ndk/aarch64-linux-android28-clang" -std=gnu11 -O3 -DNDEBUG '-DVERSION="14"' '-DEVALFILE="berserk-9b84c340af7e.nn"' \
        -s -pthread -Wl,-z,max-page-size=16384 -static *.c nn/{accumulator,evaluate}.c pyrrhic/tbprobe.c -lm -o "$work/libberserk.so"
)
download https://codeload.github.com/gab8192/Obsidian/tar.gz/refs/tags/v16.0 obsidian.tgz 5c71e1bbe4447bed471579553b5d98e98f09cfa007864ba8d8a6ff349f024311
download https://codeload.github.com/simd-everywhere/simde/tar.gz/refs/tags/v0.8.2 simde.tgz ed2a3268658f2f2a9b5367628a85ccd4cf9516460ed8604eed369653d49b25fb
tar xzf obsidian.tgz
tar xzf simde.tgz
download https://github.com/gab8192/Obsidian-nets/releases/download/nets/net87perm.bin Obsidian-16.0/net87perm.bin 26cc34cc2f8df06d2c0c0cc0c2fade6cd354326c5c73e363fa6284d3e3362b16
(
    cd Obsidian-16.0
    patch -p1 < "$patches/obsidian.patch"
    "$ndk/aarch64-linux-android28-clang++" -std=c++17 -O3 -DNDEBUG '-DEvalFile="net87perm.bin"' \
        -s -pthread -static -Wl,-z,max-page-size=16384 -DSIMDE_ENABLE_NATIVE_ALIASES -DWINTR_AVX2 \
        -I../simde-0.8.2 src/*.cpp src/fathom/src/tbprobe.c -o "$work/libobsidian.so"
)
download https://codeload.github.com/cosmobobak/viridithas/tar.gz/refs/tags/v20.0.0 viridithas.tgz 35df40fb46a1d1cd99085935b0c6d3aa73f09fd9d92066e165fdd783beb06e66
tar xzf viridithas.tgz
download https://github.com/cosmobobak/viridithas-networks/releases/download/v109/sandhi-s2-b200.nnue.zst viridithas-20.0.0/viridithas.nnue.zst 066c172e22c25ee3d3b4084ad44ff761426f906a9c536cabd0127d17413d0585
patch -d viridithas-20.0.0 -p1 < "$patches/viridithas.patch"
cp "$patches/viridithas.lock" viridithas-20.0.0/Cargo.lock
cargo build --manifest-path viridithas-20.0.0/Cargo.toml --release --locked --target aarch64-linux-android
"$ndk/llvm-strip" -o libviridithas.so "$CARGO_TARGET_DIR/aarch64-linux-android/release/viridithas"
download https://codeload.github.com/brunocodutra/cinder/tar.gz/refs/tags/v0.6.1 cinder.tgz a4e622a9e2b5416e77419d32e3891e15a276f1fda3f4b566372614ed81f683d9
download https://static.crates.io/crates/bytemuck/bytemuck-1.25.2.crate bytemuck.tgz 95832e849adfb21180ccb6826a99da14e5d266ae5c2e668e1602cf234f153797
tar xzf cinder.tgz
tar xzf bytemuck.tgz
# Rust 1.100 removed this obsolete portable_simd bound. Patch only the local copy.
sed -i '/core::simd::LaneCount<N>: core::simd::SupportedLaneCount,/d' bytemuck-1.25.2/src/{zeroable,pod}.rs
cp "$patches/cinder.lock" cinder-0.6.1/Cargo.lock
RUSTC_BOOTSTRAP=1 cargo build --config "patch.crates-io.bytemuck.path=\"$work/bytemuck-1.25.2\"" \
    --manifest-path cinder-0.6.1/Cargo.toml --profile dist --bin cinder --locked --target aarch64-linux-android
"$ndk/llvm-strip" -o libcinder.so "$CARGO_TARGET_DIR/aarch64-linux-android/dist/cinder"
download https://github.com/LeelaChessZero/lc0/releases/download/v0.32.1/lc0-v0.32.1-android.apk lc0.apk 1ceb6ac5dd454fd41417debebc1ecd40172f0a83d451b67a9fd1fa1e30470a34
unzip -p lc0.apk lib/arm64-v8a/liblc0.so >liblc0.so
install -m 755 lib{berserk,obsidian,viridithas,cinder,lc0}.so "$dest/"
