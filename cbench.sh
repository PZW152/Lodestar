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
# MAX=true: every vanilla graphics option at its maximum (render/simulation distance 32, 15x15 biome blend, 500%
# entity distance, Fabulous-style improved transparency, 8x anisotropic filtering, all particles, clouds 128)
if [ "${MAX:-false}" = true ]; then
	sed -i 's/^renderDistance:24/renderDistance:32/; s/^simulationDistance:8/simulationDistance:32/' "$R/options.txt"
	cat >> "$R/options.txt" <<'OPT'
version:5136
graphicsPreset:"custom"
biomeBlendRadius:7
entityDistanceScaling:5.0
improvedTransparency:true
improvedFog:true
cutoutLeaves:true
ao:true
entityShadows:true
renderClouds:"true"
cloudRange:128
particles:0
mipmapLevels:4
maxAnisotropyBit:3
textureFiltering:2
weatherRadius:10
OPT
fi
[ -n "$MCLANG" ] && echo "lang:$MCLANG" >> "$R/options.txt"
[ "${VSYNC:-false}" = true ] && sed -i 's/^enableVsync:false/enableVsync:true/' "$R/options.txt"
./gradlew --no-daemon -q runBenchClient "$@" > "cbench-$label.log" 2>&1 || true
grep "\[CBENCH\]" "cbench-$label.log" | sed "s/^/[$label] /" || tail -40 "cbench-$label.log"
