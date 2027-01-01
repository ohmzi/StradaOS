#!/bin/bash
# Usage: SDK_BT=<build-tools dir> SDK_JAR=<android.jar> ./build.sh
# Plays a made-up drive. For a recorded one, add DRIVE=<file>: that APK then holds the recording, so do not share it.
set -euo pipefail
K="$(realpath -m "${KEYSTORE:-$HOME/.android/debug.keystore}")"; D="${DRIVE:+$(realpath "$DRIVE")}"
cd "$(dirname "$0")"; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; mkdir $O/c $O/a
if [ -n "$D" ]; then cp "$D" $O/a/drive.txt; else python3 sample.py $O/a/drive.txt; fi
[ -f "$K" ] || { mkdir -p "$(dirname "$K")"; keytool -genkeypair -keystore "$K" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; }
javac -nowarn -source 8 -target 8 -bootclasspath "$SDK_JAR" -d $O/c src/*.java
"$SDK_BT/d8" --min-api 21 --lib "$SDK_JAR" --output $O $(find $O/c -name '*.class')
"$SDK_BT/aapt2" link -o $O/u.apk --manifest AndroidManifest.xml -A $O/a -I "$SDK_JAR"
(cd $O && zip -q u.apk classes.dex)
"$SDK_BT/zipalign" -f 4 $O/u.apk $O/z.apk
"$SDK_BT/apksigner" sign --ks "$K" --ks-pass pass:android --out CAN-Replay-EMULATOR-ONLY.apk $O/z.apk
rm -f *.idsig; ls -la CAN-Replay-EMULATOR-ONLY.apk
