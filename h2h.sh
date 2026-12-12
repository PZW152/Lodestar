#!/usr/bin/env bash
# Head-to-head: vanilla vs Fabulously Optimized performance mods vs Lodestar. Results: h2h-results.txt
cd "$(dirname "$0")"
FO=/d/Claude/zenith-opponents/fo-perf
LI=/d/Claude/zenith-opponents/lithium
out=h2h-results.txt; : > $out
row() { f=$1; echo "$2 $(grep -o 'avgFps=[0-9.]*' $f | head -1) $(grep -o 'p99=[0-9.]* ms' $f | head -1) $(grep -o '1% low fps=[0-9.]*' $f | head -1) $(grep -o 'heap used after GC: [0-9]* MB' $f) $(grep -o 'in world [0-9]* ms' $f)" >> $out; }
for round in 1 2; do
  for sc in none mobs f3 chat; do
    ./cbench.sh h_${sc}_van$round -PallOff -Pgui=$sc >/dev/null 2>&1; row cbench-h_${sc}_van$round.log "client $sc vanilla r$round"
    MODS=$FO ./cbench.sh h_${sc}_fo$round -PallOff -Pgui=$sc >/dev/null 2>&1; row cbench-h_${sc}_fo$round.log "client $sc fo r$round"
    ./cbench.sh h_${sc}_zen$round -Pgui=$sc >/dev/null 2>&1; row cbench-h_${sc}_zen$round.log "client $sc lodestar r$round"
  done
  ./bench.sh hs_van$round -PallOff >/dev/null 2>&1; echo "server vanilla r$round $(grep -o 'avg=[0-9.]* ms p50=[0-9.]* ms p95=[0-9.]* ms' bench-hs_van$round.log)" >> $out
  MODS=$LI ./bench.sh hs_li$round -PallOff >/dev/null 2>&1; echo "server lithium r$round $(grep -o 'avg=[0-9.]* ms p50=[0-9.]* ms p95=[0-9.]* ms' bench-hs_li$round.log)" >> $out
  ./bench.sh hs_zen$round >/dev/null 2>&1; echo "server lodestar r$round $(grep -o 'avg=[0-9.]* ms p50=[0-9.]* ms p95=[0-9.]* ms' bench-hs_zen$round.log)" >> $out
done
echo DONE >> $out
