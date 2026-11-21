#!/bin/bash
# Download the AMTG proprietary APKs listed in blobs.txt into ./proprietary, verifying sha256.
# Objects come from the Evolution X Git LFS server (the pinned vendor_gms commit in blobs.txt),
# or, for lines with a 5th field git:<commit>, from that vendor_gms commit on GitHub (plain blob).
# Set AMTG_BLOB_CACHE=<dir>[:<dir>...] (dirs laid out like vendor_gms) to copy from existing
# downloads instead; the first dir that has the file is used.
set -euo pipefail
cd "$(dirname "$0")"
LFS=https://git.evolution-x.org/Evolution-X-LFS/blobs.git/info/lfs
RAW=https://raw.githubusercontent.com/Evolution-X/vendor_gms
grep -v '^#' blobs.txt | while IFS='|' read -r dest sha size src origin; do
  [ -n "$dest" ] || continue
  out=proprietary/$dest; mkdir -p "$(dirname "$out")"
  if [ -f "$out" ] && [ "$(sha256sum "$out" | cut -d' ' -f1)" = "$sha" ]; then echo "ok   $dest"; continue; fi
  cached=
  IFS=: read -ra caches <<< "${AMTG_BLOB_CACHE:-}"
  for c in "${caches[@]}"; do
    if [ -n "$c" ] && [ -f "$c/$src" ]; then cached=$c/$src; break; fi
  done
  if [ -n "$cached" ]; then
    cp "$cached" "$out.part"
  elif [ "${origin%%:*}" = git ]; then
    curl -fsSL -o "$out.part" "$RAW/${origin#git:}/$src"
  else
    href=$(curl -fsS -X POST "$LFS/objects/batch" -H 'Accept: application/vnd.git-lfs+json' \
      -H 'Content-Type: application/vnd.git-lfs+json' \
      -d "{\"operation\":\"download\",\"transfers\":[\"basic\"],\"objects\":[{\"oid\":\"$sha\",\"size\":$size}]}" \
      | python3 -I -c 'import json,sys; print(json.load(sys.stdin)["objects"][0]["actions"]["download"]["href"])')
    curl -fsSL -o "$out.part" "$href"
  fi
  [ "$(sha256sum "$out.part" | cut -d' ' -f1)" = "$sha" ] || { echo "sha256 mismatch: $dest" >&2; rm -f "$out.part"; exit 1; }
  mv "$out.part" "$out"; echo "got  $dest"
done
