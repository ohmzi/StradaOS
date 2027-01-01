#!/bin/bash
# Makes both arrivals again: places, movement, pictures and sound, straight into the app. Needs python3 with numpy, scipy and Pillow
set -euo pipefail
cd "$(dirname "$0")"; A=../../app/src/main/assets; mkdir -p $A/arrive/lot $A/arrive/desert
python3 lot.py $A/arrive/lot & a=$!; python3 desert.py $A/arrive/desert & b=$!
python3 sound.py lot $A/sound/arrive_lot.wav & c=$!; python3 sound.py desert $A/sound/arrive_desert.wav & d=$!
for p in $a $b $c $d; do wait $p; done
du -ch $A/arrive $A/sound/arrive_*.wav | tail -1
