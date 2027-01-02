#!/bin/bash
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-/tmp/sdk}
bt=${BUILD_TOOLS:-$sdk/build-tools/34.0.0}
jar=${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}
out=$PWD/build
mkdir -p "$out"/{classes,assets}
cp -R ../app/src/main/assets/rustfish/{pieces,three.js,three.css,variant.js} index.html "$out/assets/"
"$bt/aapt" package -f -M AndroidManifest.xml -I "$jar" -S res -A "$out/assets" -F "$out/game.apk"
if command -v javac >/dev/null; then
 javac -source 8 -target 8 -classpath "$jar" -d "$out/classes" Game.java
else
 java -jar "$sdk/ecj.jar" -8 -proc:none -classpath "$jar" -d "$out/classes" Game.java
fi
cd "$out"
"$bt/d8" --min-api 26 --lib "$jar" --output . classes/dev/rustfish/three/*.class
zip -q game.apk classes.dex
"$bt/zipalign" -f 4 game.apk aligned.apk
if [ ! -e debug.jks ]; then
 keytool -genkeypair -keystore debug.jks -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname CN=AndroidDebug
fi
"$bt/apksigner" sign --ks debug.jks --ks-pass pass:android --out ChessThree.apk aligned.apk
"$bt/apksigner" verify --verbose ChessThree.apk
