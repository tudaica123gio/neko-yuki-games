#!/usr/bin/env bash
# Kiem thu vung an toan Android (lo camera / tai tho): bien dich NekoSafeArea voi thu vien Android 16,
# ve thu phan lap le tren may tinh (Android gia lap trong tests/stubs_android), va neu co ma nguon game thi ap ban va + bien dich vo Android cua FNaF / DDLC.
#   bash tests/run_safearea.sh [thu_muc_ma_nguon_fnaf1] [thu_muc_ma_nguon_ddlc]
set -euo pipefail
T="$(cd "$(dirname "$0")" && pwd)"; KIT="$(cd "$T/.." && pwd)"
W="$(mktemp -d)"; trap 'rm -rf "$W"' EXIT
export JAVA_TOOL_OPTIONS=""
CACHE="${XDG_CACHE_HOME:-$HOME/.cache}/neko-yuki"; mkdir -p "$CACHE"
AJ="${ANDROID_JAR:-$CACHE/android-36.jar}"
[ -f "$AJ" ] || curl -sSfL -o "$AJ" https://raw.githubusercontent.com/Sable/android-platforms/master/android-36/android.jar
JC() { javac -nowarn -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$AJ" "$@" 2>&1 | grep -v "^Note:\|Picked up" || true; }
mkdir -p "$W/c0"; JC -d "$W/c0" "$KIT"/shared/android/nekoyuki/android/NekoSafeArea.java
test -f "$W/c0/nekoyuki/android/NekoSafeArea.class" && echo "  ok  NekoSafeArea bien dich voi Android 16 (API 36)"
mkdir -p "$W/st"; javac -nowarn -encoding UTF-8 -d "$W/st" "$T"/stubs_android/android/graphics/*.java 2>&1 | grep -v "Picked up" || true
javac -nowarn -encoding UTF-8 -cp "$W/st:$W/c0:$AJ" -d "$W/st" "$T/TestSafeArea.java" 2>&1 | grep -v "Picked up" || true
java -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -Djava.awt.headless=true -cp "$W/st:$W/c0" TestSafeArea 2> >(grep -v "Picked up" >&2)
if [ -n "${1:-}" ]; then
  mkdir -p "$W/f1" && cp -r "$1/android" "$W/f1/android" && (cd "$W/f1" && patch -s -p1 < "$KIT/shared/android/integration/fnaf_MidpView_safearea.diff")
  mkdir -p "$W/f1/android/java/nekoyuki/android" && cp "$KIT"/shared/android/nekoyuki/android/NekoSafeArea.java "$W/f1/android/java/nekoyuki/android/"
  mkdir -p "$W/c1"; JC -d "$W/c1" $(find "$W/f1/android/java" -name '*.java')
  test -f "$W/c1/javax/microedition/lcdui/MidpView.class" && echo "  ok  FNaF: ap ban va + bien dich MidpView"
fi
if [ -n "${2:-}" ]; then
  mkdir -p "$W/dd" && cp -r "$2/android" "$W/dd/android" && (cd "$W/dd" && patch -s -p1 < "$KIT/shared/android/integration/ddlc_Host_safearea.diff" && patch -s -p1 < "$KIT/shared/android/integration/ddlc_MainActivity_safearea.diff")
  mkdir -p "$W/dd/android/src/nekoyuki/android" "$W/stub/ddlc" && cp "$KIT"/shared/android/nekoyuki/android/NekoSafeArea.java "$W/dd/android/src/nekoyuki/android/"
  printf 'package ddlc;\npublic class DDLC extends javax.microedition.midlet.MIDlet { protected void startApp() {} protected void pauseApp() {} protected void destroyApp(boolean u) {} }\n' > "$W/stub/ddlc/DDLC.java"
  mkdir -p "$W/c2"; JC -d "$W/c2" $(find "$W/dd/android/src" -name '*.java') "$W/stub/ddlc/DDLC.java"
  test -f "$W/c2/javax/microedition/lcdui/Host.class" && test -f "$W/c2/com/nekoyuki/ddlc/MainActivity.class" && echo "  ok  DDLC: ap ban va + bien dich Host, MainActivity"
fi
echo "VUNG AN TOAN: DAT"
