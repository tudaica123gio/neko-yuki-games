#!/usr/bin/env bash
# Kiem thu tools/backup_source.py voi mot kho Dev gia lap: luu 2 phien ban noi tiep vao source/<game>/ tren main,
# bo file build, bo khoa ky, INDEX.md, chay lai khong tao commit thua, game khac doc lap, khong ghi de README,
# va ghep lai khi kho vua bi tab khac day thay doi.
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)"; KIT="$(cd "$T/.." && pwd)"
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
ok() { if eval "$1"; then echo "  ok  $2"; else echo "FAIL: $2"; exit 1; fi; }
R="$W/remote/tudaica123gio/neko-yuki-dev.git"
git init -q --bare -b main "$R"
git clone -q "$R" "$W/dev" 2>/dev/null
( cd "$W/dev" && git checkout -q -b main && echo "# dev" > README.md && git add README.md && git -c user.name=t -c user.email=t@t commit -qm init && git push -q origin main )
BK() { python3 "$KIT/tools/backup_source.py" --dev-repo "$W/dev" "$@"; }
files() { git -C "$R" ls-tree -r --name-only main; }

P="$W/game_v1/FNaF_Java_NekoYuki_source_v1.0"
mkdir -p "$P/src" "$P/res" "$P/build/classes" "$P/android" "$P/tools/__pycache__"
echo 'class Game {}' > "$P/src/Game.java"
head -c 30000 /dev/urandom > "$P/res/bg.png"
echo "build/" > "$P/.gitignore"
echo 'x' > "$P/build/classes/Game.class"; echo 'x' > "$P/src/Old.class"
head -c 1000 /dev/urandom > "$P/FNaF_Java_NekoYuki_v1.0.jar"
head -c 500 /dev/urandom > "$P/android/fnaf-release.jks"
echo 'x' > "$P/tools/__pycache__/a.pyc"
head -c 3000 /dev/urandom > "$P/tools/lib.jar"
(cd "$W/game_v1" && zip -qr "$W/src_v1.zip" FNaF_Java_NekoYuki_source_v1.0)

echo "== sao luu v1.0 tu file zip"
BK --game fnaf1 --version 1.0 "$W/src_v1.zip" | sed 's/^/    /'
ok 'files | grep -qx "source/fnaf1/src/Game.java" && files | grep -qx "source/fnaf1/res/bg.png" && files | grep -qx "source/fnaf1/.gitignore"' "luu ma nguon + tai nguyen + .gitignore vao source/fnaf1/"
ok 'files | grep -qx "source/fnaf1/tools/lib.jar"' "giu thu vien .jar trong thu muc con"
ok '! files | grep -q "build/\|Old.class\|__pycache__"' "bo build/, *.class, __pycache__"
ok '! files | grep -q "FNaF_Java_NekoYuki_v1.0.jar"' "bo JAR dong goi o thu muc goc"
ok '! files | grep -q "fnaf-release.jks"' "khong luu khoa ky APK khi chua cho phep"
ok 'files | grep -qx README.md && git -C "$R" show main:README.md | grep -q "# dev"' "README cua kho giu nguyen"
ok 'git -C "$R" show main:source/INDEX.md | grep -q "| fnaf1\|\[fnaf1\]"' "INDEX.md co dong fnaf1 v1.0"

echo "== sao luu v1.1 tu thu muc"
cp -r "$P" "$W/v11"; echo 'class Game { int v = 11; }' > "$W/v11/src/Game.java"; echo 'note' > "$W/v11/NOTES.txt"
BK --game fnaf1 --version 1.1 --note "Them NOTES" "$W/v11" >/dev/null
ok 'test "$(git -C "$R" rev-list --count main -- source/fnaf1)" = 2' "lich su source/fnaf1: 2 lan sao luu"
ok 'git -C "$R" diff --name-only main~1 main -- source/fnaf1 | sort | tr "\n" " " | grep -q "source/fnaf1/NOTES.txt source/fnaf1/src/Game.java"' "thay dung cac file da doi"
ok 'git -C "$R" show main~1:source/fnaf1/src/Game.java | grep -q "class Game {}"' "lay lai duoc nguyen ban v1.0"
ok 'test "$(git -C "$R" show main:source/INDEX.md | grep -c "^| 20")" = 2' "INDEX.md co 2 dong"

echo "== chay lai v1.1 khong doi gi"
OUT=$(BK --game fnaf1 --version 1.1 "$W/v11"); N0=$(git -C "$R" rev-list --count main)
ok 'echo "$OUT" | grep -q "giong het"' "bao giong het, khong tao commit thua"

echo "== tab khac vua day README -> van ghep duoc, khong mat README moi"
git clone -q "$R" "$W/other" 2>/dev/null
( cd "$W/other" && echo "README moi cua tab khac" >> README.md && git -c user.name=t -c user.email=t@t commit -qam "tab khac" && git push -q origin main )
git -C "$W/dev" update-ref refs/remotes/origin/main "$(git -C "$W/dev" rev-parse refs/remotes/origin/main)"   # ban cu trong may
BK --game fnaf2 --version 1.0 --include-keys "$P" >/dev/null
ok 'git -C "$R" show main:README.md | grep -q "README moi cua tab khac"' "README cua tab khac van con"
ok 'files | grep -qx "source/fnaf2/android/fnaf-release.jks"' "--include-keys: co luu khoa ky"
ok 'files | grep -qx "source/fnaf1/NOTES.txt" && ! files | grep -qx "source/fnaf2/NOTES.txt"' "fnaf1 giu nguyen, fnaf2 doc lap"
echo "SAO LUU: TAT CA DEU DAT"
