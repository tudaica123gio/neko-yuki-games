#!/usr/bin/env bash
# Kiem thu tools/publish_build.py: cat file lon thanh phan, tao commit upload, day len kho gia lap,
# roi chay dung buoc ghep + kiem SHA-256 ma GitHub Actions se chay.
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)"; KIT="$(cd "$T/.." && pwd)"
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
ok() { if eval "$1"; then echo "  ok  $2"; else echo "FAIL: $2"; exit 1; fi; }
git init -q --bare "$W/remote/tudaica123gio/fnaf-java.git"
git clone -q "$W/remote/tudaica123gio/fnaf-java.git" "$W/kho" 2>/dev/null
( cd "$W/kho" && echo "# FNaF Java" > README.md && git add README.md \
  && git -c user.name=t -c user.email=t@t commit -qm init && git push -q origin HEAD:main )
R="$W/remote/tudaica123gio/fnaf-java.git"
MAIN0=$(git -C "$R" rev-parse main)
head -c 2700000 /dev/urandom > "$W/game.apk"        # gia lap file lon (cat theo 1 MB khi thu)
head -c 300000  /dev/urandom > "$W/game.jar"
printf 'Sua loi va them tinh nang.\n' > "$W/notes.md"

echo "== phat hanh lan 1 (v4.8)"
python3 "$KIT/tools/publish_build.py" --repo "$W/kho" --version 4.8 --title "FNaF Java v4.8" \
    --notes "$W/notes.md" --part-mb 1 "$W/game.apk:FNaF-Java-NekoYuki.apk" "$W/game.jar:FNaF-Java-NekoYuki.jar"
git clone -q -b upload "$W/remote/tudaica123gio/fnaf-java.git" "$W/ci" 2>/dev/null
ls "$W/ci/builds" | sed 's/^/  builds\//'
ok 'test -f "$W/ci/.github/workflows/publish.yml"' "co workflow trong commit upload"
ok 'test "$(git -C "$W/ci" rev-list --count HEAD)" = 1' "nhanh upload chi 1 commit (khong lam phinh kho)"
( cd "$W/ci" && bash join_release.sh )
ok 'cmp -s "$W/ci/dist/FNaF-Java-NekoYuki.apk" "$W/game.apk"' "ghep 3 phan ra dung file APK goc"
ok 'cmp -s "$W/ci/dist/FNaF-Java-NekoYuki.jar" "$W/game.jar"' "JAR giu nguyen"
ok 'grep -q "a72c\|SHA-256" "$W/ci/notes_full.md"' "ghi chu phat hanh co bang SHA-256"
ok 'test "$(git -C "$R" rev-parse main)" = "$MAIN0"' "nhanh main tren GitHub khong bi dung toi"

echo "== phan bi hong -> phai bao loi"
printf 'x' >> "$W/ci/builds/FNaF-Java-NekoYuki.apk.part001"
if ( cd "$W/ci" && bash join_release.sh ) >/dev/null 2>&1; then echo "FAIL: khong phat hien phan hong"; exit 1; fi
echo "  ok  phan hong -> dung, khong phat hanh"

echo "== phat hanh lan 2 (v4.9) de len"
head -c 400000 /dev/urandom > "$W/game.jar"
python3 "$KIT/tools/publish_build.py" --repo "$W/kho" --version 4.9 "$W/game.jar:FNaF-Java-NekoYuki.jar" >/dev/null
rm -rf "$W/ci" && git clone -q -b upload "$W/remote/tudaica123gio/fnaf-java.git" "$W/ci" 2>/dev/null
ok 'test "$(git -C "$W/ci" rev-list --count HEAD)" = 1 && head -1 "$W/ci/release.txt" | grep -q "^4.9|"' "lan 2 de len lan 1, van 1 commit"
ok 'test "$(git -C "$R" rev-parse main)" = "$MAIN0"' "main van nguyen sau lan 2"
echo "PHAT HANH: TAT CA DEU DAT"
