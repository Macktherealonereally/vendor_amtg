#!/bin/bash
# Download the AMTG proprietary APKs listed in blobs.txt into ./proprietary, verifying sha256.
# Objects come from the Evolution X Git LFS server (the pinned vendor_gms commit in blobs.txt).
# Set AMTG_BLOB_CACHE=<dir laid out like vendor_gms> to copy from an existing download instead.
set -euo pipefail
cd "$(dirname "$0")"
LFS=https://git.evolution-x.org/Evolution-X-LFS/blobs.git/info/lfs
grep -v '^#' blobs.txt | while IFS='|' read -r dest sha size src; do
  [ -n "$dest" ] || continue
  out=proprietary/$dest; mkdir -p "$(dirname "$out")"
  if [ -f "$out" ] && [ "$(sha256sum "$out" | cut -d' ' -f1)" = "$sha" ]; then echo "ok   $dest"; continue; fi
  if [ -n "${AMTG_BLOB_CACHE:-}" ] && [ -f "$AMTG_BLOB_CACHE/$src" ]; then
    cp "$AMTG_BLOB_CACHE/$src" "$out.part"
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
