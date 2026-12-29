#!/bin/bash
# Китарен тунер (Guitar Tuner)
# Copyright (C) 2026 I-AM-THE-FUTURE
# SPDX-License-Identifier: GPL-3.0-or-later
# This program is free software under the GNU General Public License
# version 3 or later. See the LICENSE file for the full text.
set -e
# Set JAVA_HOME and ANDROID_SDK to your JDK 17+ and Android SDK locations.
: "${JAVA_HOME:?Set JAVA_HOME to your JDK directory}"
: "${ANDROID_SDK:?Set ANDROID_SDK to your Android SDK directory}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_SDK/build-tools/35.0.0"
AJAR="$ANDROID_SDK/platforms/android-35/android.jar"
PROJ="$(cd "$(dirname "$0")" && pwd)"
W="$PROJ/out"
rm -rf "$W"; mkdir -p "$W/gen" "$W/classes" "$W/dex" "$W/apk"
"$BT/aapt2" compile --dir "$PROJ/app/src/main/res" -o "$W/res.zip"
"$BT/aapt2" link -o "$W/base.apk" -I "$AJAR" --manifest "$PROJ/app/src/main/AndroidManifest.xml" \
  --java "$W/gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 1.0 "$W/res.zip"
find "$PROJ/app/src/main/java" -name "*.java" > "$W/sources.txt"
find "$W/gen" -name "*.java" >> "$W/sources.txt"
javac -encoding UTF-8 -Xlint:all -source 8 -target 8 -cp "$AJAR" -d "$W/classes" @"$W/sources.txt" 2> "$W/javac.log" || { cat "$W/javac.log"; exit 1; }
echo "javac warnings: $(grep -c 'warning:' "$W/javac.log" || true) errors: $(grep -c 'error:' "$W/javac.log" || true)"
cat "$W/javac.log"
cd "$W/classes" && jar cf "$W/app.jar" . && cd "$W"
"$BT/d8" --lib "$AJAR" --min-api 26 --output "$W/dex" "$W/app.jar"
cd "$W/apk" && unzip -oq "$W/base.apk"
cp "$W/dex"/*.dex .
zip -0 -r -q "$W/unsigned.apk" . -x "*.idsig"
"$BT/zipalign" -p -f 4 "$W/unsigned.apk" "$W/aligned.apk"
# Signs with your local debug key; create it with keytool if it does not exist.
"$BT/apksigner" sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --ks "$HOME/.android/debug.keystore" \
  --ks-pass pass:android --key-pass pass:android \
  --out "$PROJ/KitarenTuner.apk" "$W/aligned.apk"
ls -lh "$PROJ/KitarenTuner.apk"
