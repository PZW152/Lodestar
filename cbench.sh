#!/usr/bin/env bash
# Client frame-time benchmark on bench-world (create it with: KEEP_WORLD=1 ./bench.sh gen -PgenOnly)
# Usage: ./cbench.sh label [gradle args]   e.g. ./cbench.sh base -PallOff
set -e
here="$(cd "$(dirname "$0")" && pwd)"; cd "$here"
label="${1:-run}"; shift || true
R=run-client-bench
rm -rf "$R/saves" "$R/logs"; mkdir -p "$R/saves"
cp -r bench-world "$R/saves/bench"
rm -rf "$R/mods"; if [ -n "$MODS" ]; then mkdir -p "$R/mods"; cp "$MODS"/*.jar "$R/mods/"; fi
cat > "$R/options.txt" <<'OPT'
maxFps:260
enableVsync:false
renderDistance:24
simulationDistance:8
onboardAccessibility:false
pauseOnLostFocus:false
tutorialStep:none
joinedFirstServer:true
skipMultiplayerWarning:true
soundCategory_master:0.0
overrideWidth:1600
overrideHeight:900
startedCleanly:true
OPT
[ "${VSYNC:-false}" = true ] && sed -i 's/^enableVsync:false/enableVsync:true/' "$R/options.txt"
./gradlew --no-daemon -q runBenchClient "$@" > "cbench-$label.log" 2>&1 || true
grep "\[CBENCH\]" "cbench-$label.log" | sed "s/^/[$label] /" || tail -40 "cbench-$label.log"
