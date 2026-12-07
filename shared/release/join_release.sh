#!/usr/bin/env bash
# Ghep cac phan .partNNN thanh file goc, kiem tra dung kich thuoc + SHA-256 trong release.txt,
# xuat ra dist/ va tao notes_full.md (ghi chu + bang ma SHA-256 de nguoi choi tu kiem tra).
set -euo pipefail
rm -rf dist; mkdir -p dist
cp notes.md notes_full.md
printf '\n\n### Mã SHA-256 (kiểm tra file tải về là bản chính thức)\n\n| File | Dung lượng | SHA-256 |\n| --- | --- | --- |\n' >> notes_full.md
n=0
while IFS='|' read -r asset size sha parts; do
  n=$((n + 1))
  [ "$n" -eq 1 ] && continue                 # dong dau: phien_ban|tieu_de
  [ -z "$asset" ] && continue
  if [ "$parts" = "0" ]; then
    cp "builds/$asset" "dist/$asset"
  else
    : > "dist/$asset"
    for i in $(seq 0 $((parts - 1))); do
      p=$(printf 'builds/%s.part%03d' "$asset" "$i")
      [ -f "$p" ] || { echo "LOI: thieu $p" >&2; exit 1; }
      cat "$p" >> "dist/$asset"
    done
  fi
  got_size=$(stat -c %s "dist/$asset")
  got_sha=$(sha256sum "dist/$asset" | cut -d' ' -f1)
  [ "$got_size" = "$size" ] || { echo "LOI: $asset sai kich thuoc ($got_size != $size)" >&2; exit 1; }
  [ "$got_sha" = "$sha" ] || { echo "LOI: $asset sai SHA-256" >&2; exit 1; }
  echo "ok  $asset  $size byte  $sha"
  mb=$(awk -v s="$size" 'BEGIN { printf "%.1f MB", s / 1048576 }')
  printf '| %s | %s | `%s` |\n' "$asset" "$mb" "$sha" >> notes_full.md
done < release.txt
