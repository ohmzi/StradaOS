#!/bin/bash
# Usage: SDK_BT=<build-tools dir> SDK_JAR=<android.jar> ./build.sh
set -euo pipefail
cd "$(dirname "$0")"; O=$(mktemp -d)
mkdir -p $O/t $O/c
javac -nowarn -d $O/t src/com/canprobe/Frames.java src/com/canprobe/Guide.java test/FramesTest.java test/GuideTest.java; java -cp $O/t com.canprobe.FramesTest; java -cp $O/t com.canprobe.GuideTest
javac -nowarn -source 8 -target 8 -bootclasspath "$SDK_JAR" -d $O/c src/com/canprobe/*.java
"$SDK_BT/d8" --min-api 21 --lib "$SDK_JAR" --output $O $(find $O/c -name '*.class')
"$SDK_BT/aapt2" link -o $O/u.apk --manifest AndroidManifest.xml -I "$SDK_JAR"
(cd $O && zip -q u.apk classes.dex)
"$SDK_BT/zipalign" -f 4 $O/u.apk $O/a.apk
mkdir -p ../signing
[ -f ../signing/canprobe-debug.keystore ] || keytool -genkeypair -keystore ../signing/canprobe-debug.keystore -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname CN=CanProbe
"$SDK_BT/apksigner" sign --ks ../signing/canprobe-debug.keystore --ks-pass pass:android --out CanProbe.apk $O/a.apk
rm -f CanProbe.apk.idsig; "$SDK_BT/apksigner" verify -v CanProbe.apk | head -5; ls -la CanProbe.apk
