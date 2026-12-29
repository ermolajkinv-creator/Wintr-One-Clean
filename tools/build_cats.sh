#!/usr/bin/env bash
# Build the lightweight, standalone edition using exactly the farm code from Wintr One.
# To sign, pass the usual apksigner options, e.g. --ks /path/to/your.p12
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d "${TMPDIR:-$PWD}/cats.XXXXXXXX")
trap 'python3 -c "import shutil,sys;shutil.rmtree(sys.argv[1])" "$out"' EXIT
export PATH="$ANDROID_HOME/build-tools/36.0.0:$PATH"
src=app/src/main/java/com/nachofarm
I="$ANDROID_HOME/platforms/android-37.2/android.jar"
mkdir -p "$out"/{res/drawable-nodpi,gen,classes}
for c in $(grep -rhoE 'R\.drawable\.[[:alnum:]_]+' "$src" | cut -d. -f3 | sort -u); do
    cp app/src/main/res/*/"$c".* "$out/res/drawable-nodpi/"
done
for icon in app/src/main/res/mipmap-*/kotiki_icon.png; do
    dir="$out/res/$(basename "$(dirname "$icon")")"
    mkdir -p "$dir"
    cp "$icon" "$dir/"
done
cat > "$out/AndroidManifest.xml" <<'MANIFEST'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.nachofarm.game.kuzya" android:versionCode="26" android:versionName="1.1.0">
    <uses-sdk android:minSdkVersion="23" android:targetSdkVersion="34"/>
    <application android:icon="@mipmap/kotiki_icon" android:label="Котики · Кузя" android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity android:configChanges="keyboardHidden|orientation|screenLayout|screenSize|smallestScreenSize" android:exported="true" android:name="com.nachofarm.game.FarmActivity" android:resizeableActivity="true" android:screenOrientation="sensorLandscape">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
MANIFEST
aapt2 compile --dir "$out/res" -o "$out/compiled.zip"
aapt2 link -I "$I" --manifest "$out/AndroidManifest.xml" --custom-package dev.wintr.suite --java "$out/gen" -o "$out/test.apk" "$out/compiled.zip"
find "$src" "$out/gen" -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 -source 11 -target 11 -classpath "$I" -d "$out/classes"
mkdir -p "$out/test-classes"
javac -encoding UTF-8 -cp "$I:$out/classes" -d "$out/test-classes" tests/CatCatalogTest.java
java -ea -cp "$I:$out/classes:$out/test-classes" com.nachofarm.farm.CatCatalogTest
jar cf "$out/game.jar" -C "$out/classes" .
d8 --min-api 23 --lib "$I" --output "$out" "$out/game.jar"
(cd "$out" && zip -q test.apk classes*.dex)
dest="${CAT_OUTPUT:-$PWD/Kotiki-1.1.0.apk}"
zipalign -f 4 "$out/test.apk" "$out/aligned.apk"
if (( $# )); then
    apksigner sign "$@" --v4-signing-enabled false --out "$dest" "$out/aligned.apk"
    apksigner verify "$dest"
else
    echo "Unsigned APK. Sign with apksigner before installing."
    cp "$out/aligned.apk" "$dest"
fi
zipalign -c 4 "$dest"
aapt dump badging "$dest" | grep -E '^package:|^launchable-activity'
