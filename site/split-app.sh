#!/usr/bin/env bash
# Splits an app file into 20 MiB parts for the download page, because one Cloudflare file may be at
# most 25 MiB. The page's server (public/_worker.js) joins the parts again.
# Usage: site/split-app.sh apk|ipa <file> "<version>"
set -euo pipefail
kind=$1 file=$2 version=$3
dir="site/public/$kind"
rm -rf "$dir" && mkdir -p "$dir"
split -b 20M -d -a 2 "$file" "$dir/part-"
python3 - "$file" "$version" "$dir" <<'PY'
import hashlib, json, os, sys
file, version, folder = sys.argv[1:4]
parts = sorted(p for p in os.listdir(folder) if p.startswith("part-"))
data = open(file, "rb").read()
json.dump({"version": version, "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "parts": parts},
          open(os.path.join(folder, "manifest.json"), "w"))
print(f"{folder}: {version}, {len(data)} bytes in {len(parts)} parts")
PY
