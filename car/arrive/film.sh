#!/bin/bash
# Films both arrivals into the app, with and without the Honda emblem. Needs node with Playwright, ffmpeg and about 10 minutes.
# Run it after any change in the places, the movement or the 3D cars. film.sh <folder for the pictures> (kept, so it can go on where it stopped)
set -euo pipefail
cd "$(dirname "$0")"; D=${1:?a folder for the pictures}; A=../../app/src/main/assets/arrive; N=${SHARES:-4}; mkdir -p "$A"
python3 - "$A" <<'P'
import sys, struct, numpy as np
sys.path.insert(0, '.'); from track import COLS
for s in ('lot', 'desert'):
    t = np.fromfile(f'scene/{s}/track.bin', '<f4').reshape(-1, len(COLS)); home, fade = t[:, COLS.index('home')], t[:, COLS.index('fade')]
    melts = np.ceil(np.argmax(fade <= 59.5) / 3) * .05      # from here on the place melts away
    open(f'{sys.argv[1]}/{s}.bin', 'wb').write(struct.pack('<ff', (len(t) - 1) / 60, melts) + np.clip(np.round(home[::2] * 255), 0, 255).astype('u1').tobytes()); print(s, (len(t) - 1) / 60, melts, len(home[::2]))
P
for q in lot-honda desert-honda lot desert; do
  s=${q%-honda}; mkdir -p "$D/$q"; w=(); for ((i = 0; i < N; i++)); do node film.js "$s" "${q#"$s"}" "$D/$q" $i $N > "$D/$q.$i.log" 2>&1 & w+=($!); done; for p in "${w[@]}"; do wait "$p"; done
  ffmpeg -y -v error -framerate 30 -i "$D/$q/%04d.png" -vf scale=out_color_matrix=bt709:out_range=tv,format=yuv420p -c:v libx264 -profile:v high -preset veryslow -crf "${CRF:-24}" -g 60 -bf 2 \
    -colorspace bt709 -color_primaries bt709 -color_trc bt709 -color_range tv -an -movflags +faststart "$A/$q.mp4"
done
ls -l "$A"
