#!/bin/bash
# Points every "Try it" button of the main README at the place where the demo is hosted.
# Usage: ./set-url.sh https://demo.example.com
set -euo pipefail
[ $# = 1 ] || { echo "Usage: $0 https://where-the-demo-is"; exit 1; }
cd "$(dirname "$0")"; new="${1%/}"; old="$(cat url.txt)"
OLD="$old" NEW="$new" perl -0pi -e 's/\Q$ENV{OLD}\E/$ENV{NEW}/g' ../../.github/README.md README.md site/index.html site/embed.js
printf '%s\n' "$new" > url.txt; echo "$old -> $new: $(grep -o "$new" ../../.github/README.md | wc -l) links"
