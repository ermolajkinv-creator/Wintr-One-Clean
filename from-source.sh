#!/usr/bin/env bash
# Run in the extracted Wintr-One directory. Requires JDK 21, Gradle and the Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
export W="$PWD" IN="$PWD/vendor" RF="$PWD/build/packaging"
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
mkdir -p "$W/offline/assets" "$RF"
if [[ ! -s offline/assets/photos.pack ]]; then
    source_apk="$PWD/Wintr-One-1.14.0.apk"
    if [[ ! -f "$source_apk" && -f Wintr-One-1.13.0.apk ]]; then source_apk="$PWD/Wintr-One-1.13.0.apk"; fi
    if [[ ! -f "$source_apk" ]]; then
        source_apk="$RF/Signal-Winter-2.7.1.apk"
        curl -fL --retry 3 'https://github.com/ermolajkinv-creator/PhoneCaseSimulator/releases/download/signal-winter-2.7.1/Signal-Winter-2.7.1.apk' -o "$source_apk"
        echo "f021ac6e46bc4dce5578d3fd33fd8a6897f1f11aee772356428d69f3fd4449a3  $source_apk" | sha256sum -c -
    fi
    unzip -p "$source_apk" assets/photos.pack > "$RF/photos.tmp"
    mv "$RF/photos.tmp" offline/assets/photos.pack
fi
sha256sum -c photos.sha256
for engine in stockfish plentychess reckless berserk obsidian viridithas cinder lc0 koivisto ethereal weiss smallbrain; do
    if [[ ! -s app/src/main/jniLibs/arm64-v8a/lib$engine.so ]]; then bash tools/engines.sh; break; fi
done
gradle --console plain :app:assembleRelease -x :app:lintVitalRelease
bash sign.sh
python3 check.py Wintr-One-1.14.0.apk

