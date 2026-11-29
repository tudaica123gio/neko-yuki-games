#!/usr/bin/env bash
# Kiem thu man tai tai nguyen (bang hoi Wi-Fi/mang, thanh tien trinh 0-100%, toc do tai, huy, loi).
# Chay: bash tests/run_download_ui.sh [thu_muc_luu_anh_chup]
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)"; KIT="$(cd "$T/.." && pwd)"
SHOTS="${1:-$(mktemp -d)}"
W="$(mktemp -d)"; PORT=18767
export JAVA_TOOL_OPTIONS=""
# game mau ~2,8 MB, 3 goi (du lieu ngau nhien: khong nen duoc, dung kich thuoc that)
mkdir -p "$W/games/uidemo/packs/chuong1/img" "$W/games/uidemo/packs/chuong2" "$W/games/uidemo/packs/nhac" "$W/me-data/root1"
head -c 1500000 /dev/urandom > "$W/games/uidemo/packs/chuong1/img/bg.png"
head -c 800000 /dev/urandom > "$W/games/uidemo/packs/chuong2/bg2.png"
printf 'Noi dung chuong 2.\n' > "$W/games/uidemo/packs/chuong2/script.txt"
head -c 500000 /dev/urandom > "$W/games/uidemo/packs/nhac/theme.ogg"
python3 "$KIT/tools/build_packs.py" --games-dir "$W/games" --out "$W/dist" >/dev/null
THROTTLE_KBPS="${THROTTLE_KBPS:-700}" python3 "$T/server.py" "$W/dist/uidemo" $PORT & SRV=$!
trap 'kill $SRV 2>/dev/null; rm -rf "$W"' EXIT
sleep 1
mkdir -p "$W/lcdui" "$W/cls"
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -d "$W/lcdui" $(find "$T/stubs/javax/microedition/lcdui" "$T/stubs/javax/microedition/midlet" -name '*.java') 2>&1 | grep -v "Picked up\|^Note:" || true
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -cp "$W/lcdui" -d "$W/cls" $(find "$T/shim" -name '*.java') \
    "$KIT"/client/j2me/nekoyuki/assets/*.java "$T/TestDownloadUI.java" 2>&1 | grep -v "Picked up\|^Note:" || true
java -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dshim.root="$W/me-data" -cp "$W/lcdui:$W/cls" \
    TestDownloadUI "http://127.0.0.1:$PORT" "$SHOTS" "$W/games/uidemo/packs" 2>&1 | grep -v "Picked up"
echo "Anh chup man tai: $SHOTS"
