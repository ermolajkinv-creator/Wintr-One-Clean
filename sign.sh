#!/bin/bash
set -euo pipefail
umask 077
mkdir -p "$HOME/.android"
key=wintr-one
name=TerraOne
if [[ "${WINDOW_PREVIEW:-0}" == 1 ]]; then
    key=terraone-window-preview
    name=TerraOne-Chess-Preview
elif [[ "${RUSTFISH_PREVIEW:-0}" == 1 ]]; then
    key=terraone-chess
    name=TerraOne-Chess
fi
ks="$HOME/.android/$key.p12"
pass="$HOME/.android/$key.pass"
if [[ "$key" == terraone-chess ]]; then
    ks="${TERRAONE_CHESS_KEYSTORE:-$HOME/.android/terraone-chess-1.23.p12}"
    pass="${TERRAONE_CHESS_PASS_FILE:-$HOME/.android/terraone-chess-1.23.pass}"
    expected=b2198c4acd0cf201fec32055b14e30ce847143261ce257661defecc044c54e5a
    if [[ ! -s "$ks" || ! -s "$pass" ]]; then
        echo "Для обновления TerraOne Chess нужен исходный ключ 1.23.0. Новый ключ не создан." >&2
        exit 1
    fi
    actual=$(keytool -exportcert -keystore "$ks" -alias "$key" -storepass:file "$pass" | sha256sum | cut -d' ' -f1)
    if [[ "$actual" != "$expected" ]]; then
        echo "Сертификат не соответствует TerraOne Chess 1.23.0. Подпись отменена." >&2
        exit 1
    fi
fi
if [ ! -e "$ks" ]; then
    openssl rand -hex 21 > "$pass"
    keytool -genkeypair -keystore "$ks" -alias "$key" -keyalg RSA -keysize 3072 -validity 10000 -storepass:file "$pass" -keypass:file "$pass" -dname "CN=$name" -storetype PKCS12
fi
out="${APK_DIR:-$PWD}/$name-1.32.0.apk"
if [ "$#" -gt 0 ];then out="$RF/check.apk";fi
zipalign -P 16 -f 4 "${APP_BUILD:-$W/app/build}/outputs/apk/release/app-release-unsigned.apk" "$RF/aligned.apk"
python3 pack.py "$RF/aligned.apk" "$IN/cat-games/Talking-Yulik-1.5.dex.zip" "${PHOTO_PACK:-$W/offline/assets/photos.pack}" "$@"
apksigner sign --ks "$ks" --ks-key-alias "$key" --ks-pass file:"$pass" --v4-signing-enabled false --out "$out" "$RF/aligned.apk"
apksigner verify --verbose "$out"
zipalign -c -P 16 4 "$out"
aapt dump badging "$out" | grep -E '^package:|^launchable-activity|^native-code'
ls -lh "$out"

