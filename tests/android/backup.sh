#!/usr/bin/env bash
# Test emulator only. Uses a fresh standalone dex and no installed app data.
set -euo pipefail
cd "$(dirname "$0")/../.."
d=$(mktemp -d)
android="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir "$d/classes" "$d/dex"
# Supply only the UI label for markdown headings to avoid bootstrapping the activity.
echo 'package dev.wintr.suite; class Notebook { static String source(String name){return name;} }' > "$d/Notebook.java"
javac --release 8 -encoding UTF-8 -cp "$android" -d "$d/classes" "$d/Notebook.java" app/src/main/java/dev/wintr/suite/NotebookBackup.java tests/android/BackupTest.java
"$ANDROID_HOME/build-tools/36.0.0/d8" --min-api 28 --lib "$android" --output "$d/dex" "$d/classes/dev/wintr/suite/"*.class
dest="/data/local/tmp/wave-notes-$$.dex"
adb push "$d/dex/classes.dex" "$dest"
adb shell chmod 444 "$dest"
adb shell dalvikvm -cp "$dest" dev.wintr.suite.BackupTest
adb shell rm "$dest"
