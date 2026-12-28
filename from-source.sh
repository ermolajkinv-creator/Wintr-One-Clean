#!/usr/bin/env bash
# Run in the extracted Wintr-One directory. Requires JDK 21, Gradle and the Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
export W="$PWD" IN="$PWD/vendor" RF="$PWD/build/packaging"
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
mkdir -p "$W/offline/assets" "$RF"
old="$PWD/Wintr-One-1.18.0.apk"
expected=4f1582804cef041aa396a822e62a38b0bb9fbbaceea41166f1065008c29fe9ed
if [[ -f "$PWD/TerraOne-Chess-1.26.0.apk" ]]; then
    old="$PWD/TerraOne-Chess-1.26.0.apk"
    expected=06b9c8348f94114363d4f5e4ec1ff4a17b975b9d9c4fc4b232a9141c99cca77f
elif [[ -f "$PWD/TerraOne-Chess-1.25.0.apk" ]]; then
    old="$PWD/TerraOne-Chess-1.25.0.apk"
    expected=b2a0ab7ab6efcdf3ed2a6fd1bec47154e5854f6b6964e2775f2be08a18277720
elif [[ -f "$PWD/TerraOne-Chess-1.24.0.apk" ]]; then
    old="$PWD/TerraOne-Chess-1.24.0.apk"
    expected=945e4101638e18625e605645503f26e1c89b1dd1d693bce28121bad473b525fd
elif [[ -f "$PWD/TerraOne-Chess-1.23.0.apk" ]]; then
    old="$PWD/TerraOne-Chess-1.23.0.apk"
    expected=653587ee299aefda42db17893b7a3d7cf484794896a7b601c96a868899edb562
elif [[ -f "$PWD/TerraOne-Chess-1.21.0.apk" ]]; then
    old="$PWD/TerraOne-Chess-1.21.0.apk"
    expected=723044f372fc51b5c6d5288f5882fc0557f7663f14b1d6fbfe3c0bed964ba205
fi
reuse=0
if [[ -f "$old" ]]; then
    echo "$expected  $old" | sha256sum -c -
    reuse=1
fi
if [[ ! -s offline/assets/photos.pack ]]; then
    source_apk="$old"
    if [[ ! -f "$source_apk" ]]; then
        source_apk="$RF/Signal-Winter-2.7.1.apk"
        curl -fL --retry 3 'https://github.com/ermolajkinv-creator/PhoneCaseSimulator/releases/download/signal-winter-2.7.1/Signal-Winter-2.7.1.apk' -o "$source_apk"
        echo "f021ac6e46bc4dce5578d3fd33fd8a6897f1f11aee772356428d69f3fd4449a3  $source_apk" | sha256sum -c -
    fi
    unzip -p "$source_apk" assets/photos.pack > "$RF/photos.tmp"
    mv "$RF/photos.tmp" offline/assets/photos.pack
fi
sha256sum -c photos.sha256
# Reuse only the verified TerraOne predecessor's engine builds when available.
for engine in stockfish plentychess reckless berserk obsidian viridithas cinder lc0 koivisto ethereal weiss smallbrain; do
    lib=arm64-v8a/lib$engine.so
    if [[ ! -s app/src/main/jniLibs/$lib ]]; then
        if [[ $reuse == 1 ]]; then
            unzip -p "$old" "lib/$lib" > "$RF/engine.tmp"
            install -Dm755 "$RF/engine.tmp" "app/src/main/jniLibs/$lib"
        else
            bash tools/engines.sh
            break
        fi
    fi
done
extra=()
name=TerraOne
if [[ "${WINDOW_PREVIEW:-0}" == 1 ]]; then
    extra+=(-PwindowPreview)
    name=TerraOne-Chess-Preview
elif [[ "${RUSTFISH_PREVIEW:-0}" == 1 ]]; then
    extra+=(-PrustfishPreview)
    name=TerraOne-Chess
fi
gradle --console plain :app:assembleRelease -x :app:lintVitalRelease "${extra[@]}"
bash sign.sh
python3 check.py "${APK_DIR:-$PWD}/$name-1.31.0.apk"

