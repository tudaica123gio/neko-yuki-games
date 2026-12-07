#!/usr/bin/env python3
"""Gộp một thư mục tài nguyên thành MỘT gói mã hoá res.nbx để nhét vào JAR/APK.

Thay vì để pn0.wav, bgm8.mp3, img/title.png... nằm trần trong JAR (ai bung ra cũng chép/sửa được),
game chỉ chứa một file res.nbx mờ. Trong game dùng shared/crypt/NekoBox.java để giải mã lúc chạy.

Cách chạy:
    python3 tools/build_box.py --src <thư mục tài nguyên> --out res.nbx --game <tên> --pass <mật khẩu>

Mật khẩu phải GIỐNG chuỗi biên dịch trong game (truyền vào NekoBox). Giữ kín mật khẩu này
(đừng đưa lên kho công khai); ở đây chỉ dùng khi đóng gói.
"""

import argparse
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import neko_crypt  # noqa: E402

SKIP = {".gitkeep", ".ds_store", "thumbs.db", "desktop.ini"}


def collect(src):
    entries = []
    for root, dirs, files in os.walk(src):
        dirs.sort()
        for name in sorted(files):
            if name.lower() in SKIP:
                continue
            full = os.path.join(root, name)
            rel = os.path.relpath(full, src).replace(os.sep, "/")
            with open(full, "rb") as f:
                entries.append((rel, f.read()))
    return entries


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True, help="thư mục tài nguyên cần mã hoá")
    ap.add_argument("--out", required=True, help="file .nbx xuất ra")
    ap.add_argument("--game", required=True, help="tên game (ghi trong gói)")
    ap.add_argument("--pass", dest="passphrase", required=True, help="mật khẩu (giống chuỗi trong game)")
    ap.add_argument("--salt", help="muối 16 byte dạng hex (bỏ trống = ngẫu nhiên)")
    a = ap.parse_args()

    if not os.path.isdir(a.src):
        print("LOI: khong thay thu muc " + a.src, file=sys.stderr)
        sys.exit(1)
    entries = collect(a.src)
    if not entries:
        print("LOI: thu muc rong", file=sys.stderr)
        sys.exit(1)
    salt = bytes.fromhex(a.salt) if a.salt else os.urandom(16)
    box = neko_crypt.build_box(a.game, entries, a.passphrase, salt)
    with open(a.out, "wb") as f:
        f.write(box)
    total = sum(len(r) for _, r in entries)
    print("Da dong goi %d tai nguyen (%d byte goc) -> %s (%d byte)"
          % (len(entries), total, a.out, len(box)))
    print("Tai nguyen trong goi (da an ten trong file):")
    for name, raw in entries:
        print("  %-28s %8d byte" % (name, len(raw)))


if __name__ == "__main__":
    main()
