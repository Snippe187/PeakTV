#!/bin/sh
# Streams the PC screen with the saved pairing: sh scripts/cast-test.sh [seconds]
cd "$(dirname "$0")/.."
LOG="$(cygpath -w "${TMPDIR:-/tmp}")\peakcast.log"
"$(ls pc/PeakTVCast-V.*.exe | sort -V | tail -1)" --run "${1:-20}" "$LOG"; cat "$LOG"
