#!/usr/bin/env bash
# Loads Lodestar together with each popular performance mod (plus Fabric API / Cloth Config as libraries) and
# records whether the game reaches the benchmark world. Results: conflicts-results.txt
cd "$(dirname "$0")"
SRC=/d/Claude/zenith-opponents/fo-perf
out=conflicts-results.txt; : > $out
for jar in "$SRC"/*.jar; do
  name=$(basename "$jar")
  case "$name" in fabric-api-*|cloth-config-*) continue;; esac
  d=$(mktemp -d); cp "$jar" "$SRC"/fabric-api-*.jar "$SRC"/cloth-config-*.jar "$d"/
  MODS=$d ./cbench.sh cf -Pframes=300 >/dev/null 2>&1
  if grep -q "\[CBENCH\] heap used after GC" cbench-cf.log; then r=OK; else r="FAIL: $(grep -a -m1 -E 'Mixin apply failed|MixinApplyError|InvalidMixinException|Incompatible mods|crashed|Exception' cbench-cf.log | cut -c1-220)"; fi
  echo "$name $r" | tee -a $out
  cp cbench-cf.log "cbench-cf-${name%.jar}.log"; rm -rf "$d"
done
MODS=$SRC ./cbench.sh cf -Pframes=300 >/dev/null 2>&1
if grep -q "\[CBENCH\] heap used after GC" cbench-cf.log; then echo "ALL-TOGETHER OK" | tee -a $out; else echo "ALL-TOGETHER FAIL" | tee -a $out; fi
cp cbench-cf.log cbench-cf-all.log
echo DONE >> $out
