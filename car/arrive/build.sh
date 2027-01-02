#!/bin/bash
# Makes both arrivals again: places, movement and pictures into scene/, sound into the app. Needs python3 with numpy, scipy and Pillow. Then run film.sh
set -euo pipefail
cd "$(dirname "$0")"; A=../../app/src/main/assets; mkdir -p scene/lot scene/desert
python3 lot.py scene/lot & a=$!; python3 desert.py scene/desert & b=$!
python3 sound.py lot $A/sound/arrive_lot.wav & c=$!; python3 sound.py desert $A/sound/arrive_desert.wav & d=$!
for p in $a $b $c $d; do wait $p; done
du -ch scene $A/sound/arrive_*.wav | tail -1
