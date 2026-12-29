#!/bin/bash
set -eu
cd "$(dirname "$0")"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/Frost/target}"
ndk="$ANDROID_HOME/ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin"
for target in aarch64-linux-android i686-linux-android;do
    abi=arm64-v8a
    if [[ "$target" == i686* ]];then abi=x86;fi
    key="CARGO_TARGET_${target^^}_LINKER"
    env "${key//-/_}=$ndk/${target}28-clang" RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384 -C strip=symbols" cargo build --manifest-path Frost/Cargo.toml --release --locked --offline --target "$target"
    mkdir -p app/src/main/jniLibs/"$abi"
    cp "$CARGO_TARGET_DIR/$target/release/frost" app/src/main/jniLibs/"$abi"/libfrost.so
done
