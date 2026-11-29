#!/usr/bin/env python3
"""Kiem tra ban build CHINH CHU co qua duoc khoa chong sua cua chinh no khong (chong bao nham "game da bi sua doi").

    python3 tools/verify_sig.py <file.apk | file.jar> [...]

Doc cac danh sach ma kiem tra nam trong file build roi doi chieu voi chinh cac file trong do:
  - nk_*.sig  : moi dong "ten<TAB>crc32[,crc32...]" (kieu DDLC; nhieu ma = nhieu ban Lite/Full/HD deu hop le)
  - neko.sig  : danh sach cua NekoGuard ("ten|kich_thuoc|16 ky tu SHA-256|o/b")
Bat ky file nao lech ma, thieu, hoac danh sach bi hong -> ban build nay se tu khoa khi nguoi choi mo -> LOI.
Chay buoc nay SAU khi dong goi xong tung ban (jar Lite / Full / HD, APK Player / Dev), truoc khi phat hanh.
Luu y: neu buoc dong goi thay file sau khi da tao danh sach (vd APK thay anh bang ban UHD) thi phai tao lai danh sach
tu dung bo file cuoi cung, hoac them ma cua ban thay the vao dong do (cach nhau dau phay).
"""
import hashlib
import sys
import zipfile
import zlib


def check(path):
    print("== %s" % path)
    try:
        z = zipfile.ZipFile(path)
    except zipfile.BadZipFile:
        print("   LOI: khong mo duoc (file hong / khong phai jar, apk)")
        return False
    names = z.namelist()
    info = {i.filename: i for i in z.infolist()}
    sigs = [n for n in names if (n.split("/")[-1].startswith("nk_") and n.endswith(".sig")) or n.split("/")[-1] == "neko.sig"]
    if not sigs:
        print("   (khong co danh sach ky nao: ban build nay khong dung khoa theo file)")
        return True
    ok_all = True
    covered = set()

    def entry(name):
        for k in (name, name.lstrip("/")):
            if k in info:
                return info[k]
        return None

    for s in sigs:
        text = z.read(s).decode("utf-8", "replace")
        bad, miss, good = [], [], 0
        if s.endswith("neko.sig"):
            lines = [l for l in text.splitlines() if l.strip()]
            if not lines or not lines[0].startswith("NEKO-SIG|1|"):
                print("   LOI: %s sai dinh dang" % s)
                ok_all = False
                continue
            for l in lines[1:]:
                p = l.split("|")
                if len(p) != 4:
                    continue
                e = entry(p[0])
                if e is None:
                    miss.append(p[0])
                    continue
                covered.add(e.filename)
                d = z.read(e.filename)
                if str(len(d)) != p[1] or not hashlib.sha256(d).hexdigest().startswith(p[2]):
                    bad.append((p[0], "kich thuoc/ma trong danh sach %s/%s" % (p[1], p[2]), "file that %d/%s" % (len(d), hashlib.sha256(d).hexdigest()[:16])))
                else:
                    good += 1
        else:
            for l in text.splitlines():
                if "\t" not in l:
                    continue
                name, codes = l.split("\t", 1)
                want = [c.strip().lower() for c in codes.split(",") if c.strip()]
                e = entry(name)
                if e is None:
                    miss.append(name)
                    continue
                covered.add(e.filename)
                crc = "%08x" % (zlib.crc32(z.read(e.filename)) & 0xFFFFFFFF)
                if crc in want:
                    good += 1
                else:
                    bad.append((name, ",".join(want), crc))
        print("   %s: %d file khop, %d lech, %d thieu" % (s, good, len(bad), len(miss)))
        for b in bad[:10]:
            print("      LECH: %s | danh sach: %s | file that: %s" % b)
        if len(bad) > 10:
            print("      ... va %d file lech khac" % (len(bad) - 10))
        for m in miss[:10]:
            print("      THIEU: %s" % m)
        if bad or miss:
            ok_all = False
    print("   => " + ("DAT: ban chinh chu se khong bi bao 'da bi sua doi'" if ok_all
                     else "LOI: ban chinh chu nay se TU KHOA khi mo - tao lai danh sach ky tu dung bo file cuoi cung"))
    return ok_all


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    sys.exit(0 if all([check(p) for p in sys.argv[1:]]) else 1)


if __name__ == "__main__":
    main()
