#!/bin/bash
# Usage: SDK_BT=<build-tools dir> SDK_JAR=<android.jar> ./build.sh
# With STRADAOS_PRIVATE=<folder of the private repo> it also checks the recorded drives, and signs with the key of the downloads.
set -euo pipefail
V="${STRADAOS_PRIVATE:+$(realpath "$STRADAOS_PRIVATE")}"
cd "$(dirname "$0")"; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT
K=${V:-..}/signing/canprobe-debug.keystore; R=(); [ -z "$V" ] || R=("$V/drives/drive-2-raw-with-dash-taps.txt" "$V/drives/parked-raw.txt")
mkdir -p $O/t $O/c
javac -nowarn -d $O/t src/com/canprobe/{Frames,Guide,Sensing,Battery}.java test/{Frames,Guide,Sensing,Battery}Test.java; java -cp $O/t com.canprobe.FramesTest; java -cp $O/t com.canprobe.GuideTest; java -cp $O/t com.canprobe.SensingTest ${R[@]+"${R[@]}"}; java -cp $O/t com.canprobe.BatteryTest ${R[@]+"${R[@]}"}
javac -nowarn -source 8 -target 8 -bootclasspath "$SDK_JAR" -d $O/c src/com/canprobe/*.java
"$SDK_BT/d8" --min-api 21 --lib "$SDK_JAR" --output $O $(find $O/c -name '*.class')
"$SDK_BT/aapt2" link -o $O/u.apk --manifest AndroidManifest.xml -I "$SDK_JAR"
(cd $O && zip -q u.apk classes.dex)
"$SDK_BT/zipalign" -f 4 $O/u.apk $O/a.apk
mkdir -p "$(dirname "$K")"
[ -f "$K" ] || keytool -genkeypair -keystore "$K" -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname CN=CanProbe
"$SDK_BT/apksigner" sign --ks "$K" --ks-pass pass:android --out CanProbe.apk $O/a.apk
rm -f CanProbe.apk.idsig; "$SDK_BT/apksigner" verify -v CanProbe.apk | head -5; ls -la CanProbe.apk
