#!/usr/bin/env bash
cd "$(dirname "$0")"; LI=/d/Claude/zenith-opponents/lithium; out=lbisect-results.txt; : > $out
for c in "" ai entity collections alloc world chunk math shapes block "ai entity"; do
  lab=lb_$(echo "${c:-none}" | tr ' ' '_')
  MODS=$LI LITHIUM_OFF="$c" ./bench.sh $lab -PallOff >/dev/null 2>&1
  echo "lithium off=[$c] $(grep -o 'avg=[0-9.]* ms' bench-$lab.log | head -1) $(grep -c 'Lithium' bench-$lab.log)" >> $out
done
./bench.sh lb_zen >/dev/null 2>&1; echo "lodestar $(grep -o 'avg=[0-9.]* ms' bench-lb_zen.log | head -1)" >> $out
echo DONE >> $out
