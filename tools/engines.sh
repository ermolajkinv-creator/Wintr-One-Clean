#!/usr/bin/env bash
# Independent UCI programs, never linked into Rustfish or the Android application.
set -euo pipefail
cd "$(dirname "$0")/.."
scripts="$PWD/tools"
dest="$PWD/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$dest" build
work=$(mktemp -d "$PWD/build/uci.XXXXXX")
cd "$work"
download() {
    curl -fsSL --retry 3 "$1" -o "$2"
    echo "$3  $2" | sha256sum -c -
}
download https://github.com/official-stockfish/Stockfish/releases/download/sf_19/stockfish-android-arm64-universal.tar.gz stock.tar.gz ebb24051aa4a222b4daaf049b882ecf1163d370c128fe02316602643f4d5e426
tar -xOzf stock.tar.gz stockfish/stockfish-android-arm64-universal > libstockfish.so
download https://github.com/Yoshie2000/PlentyChess/releases/download/b-v8.0.0/PlentyChess-8.0.0-android-neon libplentychess.so 19ccfa96dcba3d4a5d06a63381a70f807800c9a6a70c877311c37badb298d3d0
download https://codeload.github.com/codedeliveryservice/Reckless/tar.gz/refs/tags/v0.9.0 reckless.tar.gz 39a69c82b5bd8ef2b57db6c115128479a51dcd716c509360853bff41dbf9d273
download https://static.crates.io/crates/libc/libc-0.2.175.crate libc.tar.gz 6a82ae493e598baaea5209805c49bbf2ea7de956d50d7da0da1164f9c6d28543
tar -xzf reckless.tar.gz
tar -xzf libc.tar.gz
mkdir -p Reckless-0.9.0/networks
download https://github.com/codedeliveryservice/RecklessNetworks/releases/download/networks/v54-5478683c.nnue Reckless-0.9.0/networks/v54-5478683c.nnue 5478683cb1bababde29ae8f29468a99846726548fc6a0ed54cac40ab6d38efbf
ndk="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/28.2.13676358}/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ndk/aarch64-linux-android28-clang"
export CARGO_TARGET_DIR="$work/target"
# No tablebases in this build. Remove the unused C toolchain dependencies.
sed -i '/^cc =/d;/^bindgen =/d;s/^libc = .*/libc = { path = "..\/libc-0.2.175" }/' Reckless-0.9.0/Cargo.toml
# Do not stamp a parent repository's revision as the Reckless revision.
export GIT_CEILING_DIRECTORIES="$work"
cargo build --manifest-path Reckless-0.9.0/Cargo.toml --release --no-default-features --offline --target aarch64-linux-android
"$ndk/llvm-strip" -o libreckless.so "$CARGO_TARGET_DIR/aarch64-linux-android/release/reckless"
install -m 755 libstockfish.so libplentychess.so libreckless.so "$dest/"

source "$scripts/uci/extra.sh"
source "$scripts/uci/mobile.sh"
