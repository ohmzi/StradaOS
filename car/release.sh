#!/bin/bash
# After ./gradlew assembleCar: puts the signed APK in car/download, with its checksum and version.json.
# «Check for updates» in the app reads version.json on main, so the three files always go in the same commit.
# Usage: ANDROID_HOME=<sdk> car/release.sh [apk]
set -euo pipefail
cd "$(dirname "$0")/.."
apk=${1:-app/build/outputs/apk/car/StradaOS-Car.apk}; to=car/download
v=$("$(ls "$ANDROID_HOME"/build-tools/*/aapt | tail -1)" dump badging "$apk" | sed -n "s/^package: name='com.stradaos.launcher.car' .*versionName='\([^']*\)'.*/\1/p")
[[ $v =~ ^[0-9.]+-car\.[0-9]+$ ]] || { echo "Not a StradaOS Car build: $apk"; exit 1; }
[ "$(realpath "$apk")" = "$(realpath $to/StradaOS-Car.apk)" ] || cp "$apk" $to/StradaOS-Car.apk
(cd $to; sha256sum *.apk > SHA256SUMS.txt)
echo "{\"version\": \"$v\"}" > $to/version.json
echo "car/download: $v"
