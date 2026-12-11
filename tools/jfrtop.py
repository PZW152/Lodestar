"""Aggregate JFR execution samples: self time + inclusive time per method, filtered by thread name.
usage: python jfrtop.py file.jfr [thread-substring] [N] [focus-method-substring]"""
import json, subprocess, sys, collections
jfr = r"D:/dev/tools/jdk-25.0.5.1+2/bin/jfr.exe"
f = sys.argv[1]; thr = sys.argv[2] if len(sys.argv) > 2 else "Server thread"
N = int(sys.argv[3]) if len(sys.argv) > 3 else 40
focus = sys.argv[4] if len(sys.argv) > 4 else None
out = subprocess.run([jfr, "print", "--json", "--stack-depth", "96", "--events", "jdk.ExecutionSample", f], capture_output=True, text=True, encoding="utf8").stdout
ev = json.loads(out)["recording"]["events"]
selfc = collections.Counter(); inc = collections.Counter(); callers = collections.Counter(); total = 0
for e in ev:
    t = e["values"]["sampledThread"]
    name = (t or {}).get("javaName") or (t or {}).get("osName") or ""
    if thr not in name: continue
    frames = e["values"]["stackTrace"]["frames"]
    ms = [fr["method"]["type"]["name"].split(".")[-1] + "." + fr["method"]["name"] for fr in frames]
    if focus:
        idx = next((i for i, m in enumerate(ms) if focus in m), None)
        if idx is None: continue
        ms = ms[:idx + 1]
    total += 1
    if not ms: continue
    selfc[ms[0]] += 1
    for m in set(ms): inc[m] += 1
print(f"samples={total} thread~'{thr}'" + (f" focus={focus}" if focus else ""))
print("--- inclusive ---")
for m, c in inc.most_common(N): print(f"{100*c/total:6.2f}%  {m}")
print("--- self ---")
for m, c in selfc.most_common(N // 2): print(f"{100*c/total:6.2f}%  {m}")
