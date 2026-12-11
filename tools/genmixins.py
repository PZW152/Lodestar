"""Regenerates the mixin lists in zenith(.client).mixins.json from the source tree."""
import json, os, re
def scan(src_root, pkg):
    base = os.path.join(src_root, *pkg.split("."))
    out = []
    for d, _, files in os.walk(base):
        for f in files:
            if not f.endswith(".java"): continue
            text = open(os.path.join(d, f), encoding="utf8").read()
            if "@Mixin(" not in text: continue
            rel = os.path.relpath(os.path.join(d, f[:-5]), base).replace(os.sep, ".")
            out.append(rel)
    return sorted(out)
for json_path, src, pkg, key in [("src/main/resources/zenith.mixins.json", "src/main/java", "dev.zenith.mixin", "mixins"),
                                  ("src/client/resources/zenith.client.mixins.json", "src/client/java", "dev.zenith.client.mixin", "client")]:
    cfg = json.load(open(json_path, encoding="utf8"))
    cfg[key] = scan(src, pkg)
    json.dump(cfg, open(json_path, "w", encoding="utf8"), indent="\t")
    print(json_path, len(cfg[key]), "mixins")
