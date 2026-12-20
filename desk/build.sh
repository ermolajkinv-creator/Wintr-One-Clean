#!/usr/bin/env bash
# Build the small companion from the same source as the main Android app.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}
tools=${BUILD_TOOLS:-$sdk/build-tools/36.0.0}
jar=${ANDROID_JAR:-$sdk/platforms/android-37.2/android.jar}
keydir=${WINTR_DESK_KEYS:-$HOME/.android/wintr-one-desk}
out=$PWD/build/desk
mkdir -p "$out" "$keydir"
d=$(mktemp -d "$out/build.XXXXXX")
trap 'rm -rf -- "$d"' EXIT
base=app/src/main
java=$base/java/dev/wintr/suite
mkdir -p "$d"/{classes,gen,dex,assets,res/{drawable,drawable-nodpi,raw}}
cp "$base"/res/drawable/{ic_launcher,ic_localmind,island_icon,logo,one_explore,one_note,one_wave,sever,wave_mark,winter,winter_icon,winter_mark,winter_menu,winter_tube,wintr_one,wn}.xml "$d/res/drawable/"
cp "$base"/res/drawable-nodpi/{kuzya,yulik}.webp "$d/res/drawable-nodpi/"
cp "$base"/res/raw/wave_*.ogg "$d/res/raw/"
cp "$base"/assets/{Android-Modules-Catalog.html,Wintru.html,Sever.html,Wintr-Minimal-16.gmd} "$d/assets/"
"$tools/aapt2" compile --dir "$d/res" -o "$d/compiled.zip"
"$tools/aapt2" link -I "$jar" --manifest desk/AndroidManifest.xml --custom-package dev.wintr.suite --java "$d/gen" -A "$d/assets" -0 ogg -o "$d/unsigned.apk" "$d/compiled.zip"
javac --release 17 -encoding UTF-8 -cp "$jar" -d "$d/classes" "$d/gen/dev/wintr/suite/R.java" desk/DeskApp.java \
  "$java"/{Home,Desk,Document,CatMelody,Search,Notebook,NotebookBackup,Wave,WaveCover,WaveLibrary,WaveQueue,WaveService,WintrDock,SteamDesk,WinterLibrary,WinterTools}.java \
  "$base"/java/dev/sever/polarnight/*.java
"$tools/d8" --min-api 28 --lib "$jar" --output "$d/dex" "$d/classes"/dev/{wintr/suite,sever/polarnight}/*.class
python3 - "$d" <<'PY'
from pathlib import Path
import sys,zipfile
d=Path(sys.argv[1])
with zipfile.ZipFile(d/'unsigned.apk','a') as z:
    for dex in sorted((d/'dex').glob('classes*.dex')):z.write(dex,dex.name,zipfile.ZIP_DEFLATED)
PY
"$tools/zipalign" -f -P 16 4 "$d/unsigned.apk" "$d/aligned.apk"
if [[ ! -e "$keydir/key.p12" && ! -e "$keydir/pass" ]]; then
    (set -o noclobber; openssl rand -hex 24 > "$keydir/pass")
    keytool -genkeypair -storetype PKCS12 -keystore "$keydir/key.p12" -alias desk -keyalg RSA -keysize 3072 \
        -validity 10000 -storepass:file "$keydir/pass" -keypass:file "$keydir/pass" -dname "CN=Wintr One Desk"
fi
"$tools/apksigner" sign --ks "$keydir/key.p12" --ks-pass file:"$keydir/pass" --v4-signing-enabled false --out "$d/desk.apk" "$d/aligned.apk"
"$tools/apksigner" verify --verbose "$d/desk.apk"
"$tools/zipalign" -c -P 16 4 "$d/desk.apk"
mv "$d/desk.apk" "$out/Wintr-One-Desk.apk"
sha256sum "$out/Wintr-One-Desk.apk"
