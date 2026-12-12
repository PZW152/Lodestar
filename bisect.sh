#!/usr/bin/env bash
cd "$(dirname "$0")"
C=run-client-bench/config/lodestar.properties; FULL=/d/Claude/zenith-opponents/zenith.properties.full
out=bisect-results.txt; : > $out
run() { label=$1; off=$2; shift 2; cp $FULL $C; for k in $off; do sed -i "s/^$k=true/$k=false/" $C; done; ./cbench.sh $label "$@" >/dev/null 2>&1; echo "$label off=[$off] $(grep -o 'avgFps=[0-9.]*' cbench-$label.log) $(grep -o '1% low fps=[0-9.]*' cbench-$label.log)" >> $out; }
for r in 1 2 3; do
  run bs_van$r "" -PallOff
  run bs_all$r ""
  run bs_noblit$r "client.render.dxgi_blit_targets"
  run bs_norender$r "client.render.dxgi_blit_targets client.render.dxgi_latency client.render.pipeline_cache client.render.entity_culling"
done
cp $FULL $C; echo DONE >> $out
