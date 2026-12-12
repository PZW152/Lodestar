#!/usr/bin/env bash
# Finds every Lodestar feature that collides with one mod: run, read the mixin error, switch that feature off, repeat.
cd "$(dirname "$0")"
jar="$1"; out=yield-results.txt; : > $out
d=$(mktemp -d); cp "$jar" "$d"/
for i in $(seq 1 20); do
  MODS=$d ./cbench.sh yd -Pframes=300 >/dev/null 2>&1
  if grep -q "\[CBENCH\] heap used after GC" cbench-yd.log; then echo "OK after $i runs" | tee -a $out; break; fi
  m=$(grep -a -E "ERROR|Caused by|Exception" cbench-yd.log | grep -a -v oshi | grep -a -o -m1 -E "dev\.lodestar\.(client\.)?mixin\.[a-z_.]+\.[A-Z][A-Za-z]*")
  if [ -z "$m" ]; then echo "STUCK: $(grep -a -m3 -E 'Caused by|ERROR' cbench-yd.log | grep -av oshi | cut -c1-300)" | tee -a $out; break; fi
  key=$(echo "$m" | sed -E 's/^dev\.lodestar\.client\.mixin\./client./; s/^dev\.lodestar\.mixin\.//; s/\.[A-Z][A-Za-z]*$//')
  echo "$key  ($m)" | tee -a $out
  case "$key" in core*|client.core*) echo "CORE conflict, stop" | tee -a $out; break;; esac
  sed -i "s/^$key=.*/$key=false/" run-client-bench/config/lodestar.properties
  grep -q "^$key=" run-client-bench/config/lodestar.properties || echo "$key=false" >> run-client-bench/config/lodestar.properties
done
rm -rf "$d"
