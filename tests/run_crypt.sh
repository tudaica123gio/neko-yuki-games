#!/usr/bin/env bash
# Kiem thu ma hoa tai nguyen: dong goi bang Python (tools/build_box.py), doc/giai ma bang Java (NekoBox).
# Chay: bash tests/run_crypt.sh
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)"; KIT="$(cd "$T/.." && pwd)"
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
export JAVA_TOOL_OPTIONS=""
PASS="NekoYuki::demo::khoa-bi-mat-123"

# bo tai nguyen mau giong anh chup: nhieu .wav 14KB, mp3, mid, anh trong thu muc con
mkdir -p "$W/res/img"
for i in $(seq 0 9); do head -c 14070 /dev/urandom > "$W/res/pn$i.wav"; done
head -c 710000 /dev/urandom > "$W/res/bgm8.mp3"
head -c 2910   /dev/urandom > "$W/res/bgm7.mid"
head -c 40000  /dev/urandom > "$W/res/img/title.png"

echo "== dong goi res.nbx bang Python"
python3 "$KIT/tools/build_box.py" --src "$W/res" --out "$W/res.nbx" --game demo --pass "$PASS" | head -3

echo "== Python tu giai ma lai (kiem tra dinh dang trong noi bo Python)"
python3 -I - "$W/res.nbx" "$W/res" "$PASS" "$KIT/tools" <<'PY'
import sys, os, struct
sys.path.insert(0, sys.argv[4])
import neko_crypt as nc
f = open(sys.argv[1], "rb").read(); src = sys.argv[2]; pw = sys.argv[3]
assert f[:4] == b"NBX1"
salt = f[4:20]; dirlen = struct.unpack(">I", f[21:25])[0]
key = nc.derive_key(pw, salt)
d = nc.crypt(key, nc.nonce(0), f[25:25+dirlen]).decode("utf-8").split("\n")
assert d[0].startswith("NBOX1|demo|")
off = 25 + dirlen; n = 0
for line in d[1:]:
    if not line: continue
    name, ln, tag = line.split("\t"); ln = int(ln)
    pt = nc.crypt(key, nc.nonce(n+1), f[off:off+ln]); off += ln; n += 1
    want = open(os.path.join(src, name), "rb").read()
    assert pt == want, name
    assert nc.tag16(pt).hex() == tag
print("  ok  Python giai ma lai khop ban goc (%d tai nguyen)" % n)
PY

echo "== bien dich NekoBox/NekoCrypt (Java 7/8, dung cho ca J2ME lan Android)"
mkdir -p "$W/cls"
javac -nowarn -encoding UTF-8 --release 8 -Xlint:-options -d "$W/cls" "$KIT"/shared/crypt/nekoyuki/crypt/*.java "$T/TestCrypt.java" 2>&1 | grep -v "^Note:" || true

echo "== Java doc va giai ma goi Python tao ra"
java -Dfile.encoding=UTF-8 -cp "$W/cls" TestCrypt "$W/res.nbx" "$W/res" "$PASS"
echo "TAT CA DEU DAT"
