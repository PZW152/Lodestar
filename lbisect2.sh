#!/usr/bin/env bash
cd "$(dirname "$0")"; LI=/d/Claude/zenith-opponents/lithium; out=lbisect2-results.txt; : > $out
MODS=$LI ./bench.sh lw_warm -PallOff >/dev/null 2>&1
for c in "" ai.task ai.sensor ai.poi ai.pathing ai.useless_sensors ai.useless_behaviors ai.non_poi_block_search entity.collisions entity.inactive_navigations entity.equipment_tracking entity.fast_retrieval entity.replace_entitytype_predicates ""; do
  lab=lc_$(echo "${c:-none}" | tr '. ' '__')
  MODS=$LI LITHIUM_OFF="$c" ./bench.sh $lab -PallOff >/dev/null 2>&1
  echo "lithium off=[$c] $(grep -o 'avg=[0-9.]* ms' bench-$lab.log | head -1)" >> $out
done
echo DONE >> $out
