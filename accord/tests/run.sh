#!/bin/bash
# Usage: ANDROID_JAR=<sdk>/platforms/android-35/android.jar accord/tests/run.sh
set -euo pipefail
cd "$(dirname "$0")"; S=../../app/src/main/java/com/stradaos/launcher; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT
src() { for f in "$@"; do echo "$S/$f.java"; done; }
mkdir "$O/a" "$O/b"
# Guard.java stands in for the app's crash log; MtcTest only lends its helpers (it needs a recorded drive to run)
javac -nowarn -encoding UTF-8 -cp "$ANDROID_JAR" -d "$O/a" Guard.java MtcTest.java {Arrival,Clima,Turn,Extras}Test.java \
  $(src Arrival Trips Flow Motion Turn Mtc DoorWarn FuelPlan Habits Track LimitPack YearStats)
echo 'package com.stradaos.launcher; class Nav { static class Place { String name; double lat, lon; } static class Step { int type, mod; String road; double lat, lon, meters; } }' > "$O/Nav.java"
javac -nowarn -encoding UTF-8 -cp "$ANDROID_JAR" -d "$O/b" "$O/Nav.java" GoogleNavTest.java $(src GoogleNav)
for t in Arrival Clima Turn Extras; do echo "== $t"; java -cp "$O/a:$ANDROID_JAR" "com.stradaos.launcher.${t}Test"; done
echo "== GoogleNav"; java -cp "$O/b:$ANDROID_JAR" com.stradaos.launcher.GoogleNavTest
