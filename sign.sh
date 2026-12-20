#!/bin/bash
set -eu
umask 077
mkdir -p "$HOME/.android"
ks="$HOME/.android/wintr-one.p12"
pass="$HOME/.android/wintr-one.pass"
if [ ! -e "$ks" ]; then
    openssl rand -hex 21 > "$pass"
    keytool -genkeypair -keystore "$ks" -alias wintr-one -keyalg RSA -keysize 3072 -validity 10000 -storepass:file "$pass" -keypass:file "$pass" -dname "CN=Wintr One" -storetype PKCS12
fi
out="$PWD/Wintr-One-1.18.0.apk"
if [ "$#" -gt 0 ];then out="$RF/check.apk";fi
zipalign -P 16 -f 4 "$W/app/build/outputs/apk/release/app-release-unsigned.apk" "$RF/aligned.apk"
python3 pack.py "$RF/aligned.apk" "$IN/cat-games/Talking-Yulik-1.5.dex.zip" "$W/offline/assets/photos.pack" "$@"
apksigner sign --ks "$ks" --ks-pass file:"$pass" --v4-signing-enabled false --out "$out" "$RF/aligned.apk"
apksigner verify --verbose "$out"
zipalign -c -P 16 4 "$out"
aapt dump badging "$out" | grep -E '^package:|^launchable-activity|^native-code'
ls -lh "$out"

