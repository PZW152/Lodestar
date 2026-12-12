#!/usr/bin/env bash
# Usage: ./bench.sh [label] [extra gradle args...]   e.g. ./bench.sh base -PallOff   ./bench.sh lodestar
# Snapshots the current sources into ../lodestar-bench and runs the dedicated-server benchmark there,
# so editing can continue while it runs. Results: bench-<label>.log (grep [BENCH]).
set -e
here="$(cd "$(dirname "$0")" && pwd)"
label="${1:-run}"; shift || true
B="$here/../lodestar-bench-$label"
rm -rf "$B"; mkdir -p "$B/run-bench"
cp -r "$here/src" "$here/gradle" "$here/gradlew" "$here/build.gradle" "$here/settings.gradle" "$here/gradle.properties" "$B/"
cp "$here/run-bench/eula.txt" "$here/run-bench/server.properties" "$B/run-bench/"
[ -d "$here/run-bench/config" ] && cp -r "$here/run-bench/config" "$B/run-bench/"
if [ -n "$WORLD" ]; then cp -r "$WORLD" "$B/run-bench/world"; fi
if [ -n "$MODS" ]; then mkdir -p "$B/run-bench/mods"; cp "$MODS"/*.jar "$B/run-bench/mods/"; fi
if [ -n "$LITHIUM_OFF" ]; then mkdir -p "$B/run-bench/config"; for c in $LITHIUM_OFF; do echo "mixin.$c=false" >> "$B/run-bench/config/lithium.properties"; done; fi
cd "$B"
./gradlew --no-daemon -q runBenchServer "$@" > "$here/bench-$label.log" 2>&1 || true
cd "$here"
if [ -n "$KEEP_WORLD" ] && [ -d "$B/run-bench/world" ]; then rm -rf "$here/bench-world"; cp -r "$B/run-bench/world" "$here/bench-world"; fi
rm -rf "$B"
grep "\[BENCH\]" "bench-$label.log" | sed "s/^/[$label] /" || tail -40 "bench-$label.log"
