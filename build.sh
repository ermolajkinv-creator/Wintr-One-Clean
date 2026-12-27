#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
native=$(realpath "${NATIVE_DIR:-work}")
output=$(realpath -m "${1:-out/TerraEmu-0.4.0.apk}")
mkdir -p "$(dirname "$output")"
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
android="$ANDROID_HOME/platforms/android-36/android.jar"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{classes,gen,assets}
for library in libarmvm.so libpcvm.so libguard.so;do
    test -s "$native/lib/arm64-v8a/$library"
done
cp -r "$native/fw" "$tmp/assets/fw"
cp native/cache.ext4.gz native/userdata.blocks.gz "$tmp/assets/fw/"
cat NOTICE LICENSE "$native/q/COPYING.LIB" licences/*.txt "$native/fw/edk2-licenses.txt" > "$tmp/assets/LICENSES.txt"
aapt2 compile --dir res -o "$tmp/res.zip"
aapt2 link -I "$android" --manifest AndroidManifest.xml -o "$tmp/app.apk" --java "$tmp/gen" "$tmp/res.zip"
find src "$tmp/gen" -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 --release 11 -cp "$android" -d "$tmp/classes"
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
d8 --min-api 29 --lib "$android" --output "$tmp" "$tmp/classes.jar"
(cd "$tmp" && zip -q -r app.apk classes*.dex assets)
(cd "$native" && zip -q "$tmp/app.apk" lib/arm64-v8a/{libarmvm,libpcvm,libguard}.so)
zipalign -P 16 -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
(
umask 077
dir="${SIGNING_DIR:-$HOME/.android/terraemu-keys}"
mkdir -p "$dir"
ks="$dir/terraemu.p12"
pass="$dir/key.pass"
if [[ ! -f "$ks" ]];then
    if [[ ! -f "$pass" ]];then openssl rand -hex 21 > "$pass";fi
    keytool -genkeypair -keystore "$ks" -alias terraemu -keyalg RSA -keysize 3072 -validity 10000 -storepass:file "$pass" -keypass:file "$pass" -dname "CN=TerraEmu" -storetype PKCS12
fi
apksigner sign --ks "$ks" --ks-pass file:"$pass" --v4-signing-enabled false --out "$tmp/final.apk" "$tmp/aligned.apk"
)
apksigner verify --verbose "$tmp/final.apk"
zipalign -c -P 16 4 "$tmp/final.apk"
unzip -tq "$tmp/final.apk"
aapt dump badging "$tmp/final.apk"|grep -E '^(package:|native-code:|launchable-activity:|sdkVersion|targetSdkVersion)'
cp "$tmp/final.apk" "$output"
chmod 644 "$output"
sha256sum "$output"
