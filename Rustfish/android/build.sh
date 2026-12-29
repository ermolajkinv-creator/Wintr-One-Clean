#!/usr/bin/env bash
# Build the native engine, compile the Android UI, align and sign the APK.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the SDK path}"
bt="$ANDROID_HOME/build-tools/${BUILD_TOOLS:-36.0.0}"
platform="$ANDROID_HOME/platforms/android-36/android.jar"
ndk="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/28.2.13676358}/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$PWD/target}"
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
mkdir -p "$temp"/{gen,classes,dex}
build_native() {
    local target="$1" arch="$2" compiler="$3"
    local envkey="CARGO_TARGET_${target^^}_LINKER"
    env "${envkey//-/_}=$ndk/${compiler}28-clang" \
        RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384 -C strip=symbols" \
        cargo build --locked --offline --release --target "$target"
    mkdir -p "$temp/lib/$arch"
    install -m755 "$CARGO_TARGET_DIR/$target/release/rustfish" "$temp/lib/$arch/librustfish.so"
}
build_native aarch64-linux-android arm64-v8a aarch64-linux-android
build_native i686-linux-android x86 i686-linux-android
build_native x86_64-linux-android x86_64 x86_64-linux-android
"$bt/aapt2" compile --dir android/res -o "$temp/res.zip"
"$bt/aapt2" link -I "$platform" --manifest android/AndroidManifest.xml --java "$temp/gen" -o "$temp/base.apk" "$temp/res.zip"
find android/src "$temp/gen" -type f -name '*.java' -print > "$temp/src-list"
javac -encoding UTF-8 --release 8 -classpath "$platform" -d "$temp/classes" @"$temp/src-list"
jar cf "$temp/ui.jar" -C "$temp/classes" .
"$bt/d8" --release --min-api 28 --lib "$platform" --output "$temp/dex" "$temp/ui.jar"
(cd "$temp" && zip -q -r base.apk lib && cd dex && zip -q ../base.apk classes*.dex)
"$bt/zipalign" -P 16 -f 4 "$temp/base.apk" "$temp/aligned.apk"
ks="${RF_KEYSTORE:-$HOME/.android/rustfish-dev.p12}"
export RF_PASSWORD="${RF_PASSWORD:-android}"
if [ ! -f "$ks" ]; then
    mkdir -p "$(dirname "$ks")"
    keytool -genkeypair -keystore "$ks" -alias rustfish -keyalg RSA -keysize 3072 -validity 10000 \
        -storepass:env RF_PASSWORD -keypass:env RF_PASSWORD -dname "CN=Rustfish Development" -storetype PKCS12
fi
apk=Rustfish-0.3.0.apk
"$bt/apksigner" sign --ks "$ks" --ks-pass env:RF_PASSWORD --out "$apk" "$temp/aligned.apk"
"$bt/apksigner" verify --verbose "$apk"
"$bt/zipalign" -c -P 16 4 "$apk"
ls -lh "$apk"
