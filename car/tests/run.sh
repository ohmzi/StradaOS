#!/bin/bash
# Usage: ANDROID_JAR=<sdk>/platforms/android-35/android.jar car/tests/run.sh
# With STRADAOS_PRIVATE=<folder of the private repo> it also runs the tests that need recorded drives. Those stay there, with the drives.
set -euo pipefail
V="${STRADAOS_PRIVATE:+$(realpath "$STRADAOS_PRIVATE")}"
cd "$(dirname "$0")"; S=../../app/src/main/java/com/stradaos/launcher; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT
src() { for f in "$@"; do echo "$S/$f.java"; done; }
mkdir "$O/a" "$O/b"
# Guard.java stands in for the app's crash log; MtcTest only lends its helpers (it needs a recorded drive to run)
javac -nowarn -encoding UTF-8 -cp "$ANDROID_JAR" -d "$O/a" Guard.java MtcTest.java {Arrival,Clima,Turn,Extras,Vehicle,Cues,Volume,NetFail}Test.java \
  $(src Arrival Trips Flow Motion Turn Mtc DoorWarn FuelPlan Habits Track LimitPack YearStats Vehicle Meter Cues VolumeBox VolumeLevel NetFail)
echo 'package com.stradaos.launcher; class Nav { static class Place { String name; double lat, lon; } static class Step { int type, mod; String road; double lat, lon, meters; } }' > "$O/Nav.java"
javac -nowarn -encoding UTF-8 -cp "$ANDROID_JAR" -d "$O/b" "$O/Nav.java" GoogleNavTest.java $(src GoogleNav)
for t in Arrival Clima Turn Extras Vehicle Cues Volume NetFail; do echo "== $t"; java -cp "$O/a:$ANDROID_JAR" "com.stradaos.launcher.${t}Test"; done
mkdir "$O/d"; javac -nowarn -encoding UTF-8 -cp "$O/a:$ANDROID_JAR" -d "$O/d" UpdatesTest.java $(src Updates Net I18n)
V3=$(sed -n 's/.*"version": *"\([^"]*\)".*/\1/p' ../download/version.json)
echo "== Updates"; java -cp "$O/d:$O/a:$ANDROID_JAR" com.stradaos.launcher.UpdatesTest "$V3"
# the number the app compares with must be the one of the APK next to it
if AAPT=$(ls "$(dirname "$ANDROID_JAR")"/../../build-tools/*/aapt 2>/dev/null | tail -1) && [ -n "$AAPT" ]; then
  "$AAPT" dump badging ../download/StradaOS-Car.apk | grep -q "versionName='$V3'" || { echo "car/download/version.json says $V3 and the APK does not: run car/release.sh"; exit 1; }
fi
echo "== GoogleNav"; java -cp "$O/b:$ANDROID_JAR" com.stradaos.launcher.GoogleNavTest
[ -n "$V" ] || { echo "All OK. Recorded drives: skipped, STRADAOS_PRIVATE is not set"; exit 0; }
mkdir "$O/c"; D=$V/drives; one=$D/drive-1-broadcasts.txt; two=$D/drive-2-raw-with-dash-taps.txt
javac -nowarn -encoding UTF-8 -cp "$O/a:$ANDROID_JAR" -d "$O/c" "$V"/tests/{FlowOld,FlowV6,FlowTest,FlowLagTest,HondaTest,MotionTest,TripsTest}.java
drive() { echo "== $1, recorded"; java -cp "$O/c:$O/a:$ANDROID_JAR" "com.stradaos.launcher.$1Test" "${@:2}"; }
drive Mtc "$one"; drive Flow "$two"; drive FlowLag "$two"; drive Motion "$two"; drive Trips "$one" "$two"
drive Honda "$D/drive-3-honda-display.csv"; drive Honda "$D/drive-4-honda-display.csv"
echo "All OK, with the recorded drives"
