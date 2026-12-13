#!/usr/bin/env python3
"""Sao lưu mã nguồn game lên kho Dev riêng tư (neko-yuki-dev) để KHÔNG BAO GIỜ mất mã nguồn.

Chạy sau MỖI bản build (hoặc mỗi khi sửa xong một phần):
    python3 tools/backup_source.py --dev-repo ../neko-yuki-dev --game fnaf1 --version 4.8 <thư mục nguồn | file .zip>

Mã nguồn nằm ở  source/<game>/  trên nhánh main của kho Dev. Mỗi lần sao lưu là một commit nối tiếp
(giữ đủ lịch sử, xem được từng thay đổi, lấy lại được mọi phiên bản cũ), và một dòng mới trong source/INDEX.md.
    lịch sử của game : https://github.com/<chủ>/neko-yuki-dev/commits/main/source/<game>
    tải mới nhất     : https://github.com/<chủ>/neko-yuki-dev/archive/refs/heads/main.zip
    tải đúng 1 lần   : https://github.com/<chủ>/neko-yuki-dev/archive/<commit>.zip
(kho riêng tư: đăng nhập GitHub rồi mở link).

Không lưu file sinh ra khi build (build/, *.class, JAR/JAD/APK đóng gói ở thư mục gốc...), theo .gitignore của dự án
cộng thêm danh sách mặc định bên dưới. Khoá ký APK (*.jks, *.keystore) KHÔNG lưu trừ khi thêm --include-keys.
File nào trên 95 MB bị bỏ qua và báo ra (GitHub chặn file trên 100 MB).
"""

import argparse
import datetime
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

DEFAULT_EXCLUDES = """
build/
out/
bin/
.gradle/
.idea/
__pycache__/
node_modules/
*.class
*.pyc
/*.jar
/*.jad
/*.apk
/*.aab
/*.idsig
/*.exe
dist/*.jar
dist/*.jad
dist/*.apk
.DS_Store
Thumbs.db
"""
KEY_EXCLUDES = "*.jks\n*.keystore\n*.p12\n*.pk8\n"
MAX_FILE = 95 * 1024 * 1024


def run(args, env=None, cwd=None, check=True):
    r = subprocess.run(args, env=env, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if check and r.returncode != 0:
        raise SystemExit("LOI: %s\n%s" % (" ".join(args), r.stderr.strip()))
    return r


def source_root(path, tmp):
    """Thư mục nguồn; nếu là .zip thì giải nén (zip chỉ có một thư mục gốc thì lấy thư mục đó)."""
    if os.path.isdir(path):
        return os.path.abspath(path)
    if not zipfile.is_zipfile(path):
        raise SystemExit("LOI: khong phai thu muc hay file zip: " + path)
    out = os.path.join(tmp, "src")
    with zipfile.ZipFile(path) as z:
        for m in z.infolist():
            name = m.filename
            if name.startswith("/") or ".." in name.split("/"):
                raise SystemExit("LOI: zip co duong dan khong an toan: " + name)
        z.extractall(out)
    kids = [k for k in os.listdir(out) if k != "__MACOSX"]
    if len(kids) == 1 and os.path.isdir(os.path.join(out, kids[0])):
        return os.path.join(out, kids[0])
    return out


def owner_repo(url):
    path = url.rstrip("/")
    if path.endswith(".git"):
        path = path[:-4]
    parts = re.split(r"[/:]", path)
    return parts[-2], parts[-1]


def main():
    ap = argparse.ArgumentParser(description="Sao lưu mã nguồn game lên kho Dev riêng tư")
    ap.add_argument("--dev-repo", required=True, help="thư mục kho neko-yuki-dev đã clone")
    ap.add_argument("--game", required=True, help="mã game: fnaf1, fnaf2, ddlc, uma...")
    ap.add_argument("--version", required=True, help="phiên bản, ví dụ 4.8")
    ap.add_argument("--note", default="", help="ghi chú ngắn cho lần sao lưu")
    ap.add_argument("--include-keys", action="store_true", help="lưu cả khoá ký APK (*.jks, *.keystore)")
    ap.add_argument("--remote", default="origin")
    ap.add_argument("--no-push", action="store_true", help="chỉ tạo commit + nhãn, không đẩy (kiểm thử)")
    ap.add_argument("source", help="thư mục mã nguồn hoặc file .zip mã nguồn")
    a = ap.parse_args()

    if not re.match(r"^[a-z0-9][a-z0-9_-]*$", a.game):
        raise SystemExit("LOI: ma game chi gom chu thuong, so, - _ : " + a.game)
    if not re.match(r"^[0-9A-Za-z._-]+$", a.version):
        raise SystemExit("LOI: phien ban chi gom chu, so, . _ - : " + a.version)
    dev = os.path.abspath(a.dev_repo)
    gitdir = run(["git", "-C", dev, "rev-parse", "--absolute-git-dir"]).stdout.strip()
    url = run(["git", "-C", dev, "remote", "get-url", a.remote]).stdout.strip()
    owner, name = owner_repo(url)

    tmp = tempfile.mkdtemp(prefix="nk-backup-")
    try:
        src = source_root(a.source, tmp)
        excl = os.path.join(tmp, "excludes")
        with open(excl, "w") as f:
            f.write(DEFAULT_EXCLUDES + ("" if a.include_keys else KEY_EXCLUDES))
        env = dict(os.environ)
        env["GIT_INDEX_FILE"] = os.path.join(tmp, "index")
        env.setdefault("GIT_AUTHOR_NAME", "Neko Yuki")
        env.setdefault("GIT_AUTHOR_EMAIL", "tudaica123gio@users.noreply.github.com")
        env.setdefault("GIT_COMMITTER_NAME", env["GIT_AUTHOR_NAME"])
        env.setdefault("GIT_COMMITTER_EMAIL", env["GIT_AUTHOR_EMAIL"])
        g = ["git", "--git-dir", gitdir, "--work-tree", src, "-c", "core.excludesFile=" + excl,
             "-c", "core.autocrlf=false", "-c", "core.safecrlf=false"]

        # bo qua file qua lon truoc khi them
        big = []
        for root, dirs, files in os.walk(src):
            dirs[:] = [d for d in dirs if d != ".git"]
            for fn in files:
                p = os.path.join(root, fn)
                if os.path.getsize(p) > MAX_FILE:
                    big.append(os.path.relpath(p, src).replace(os.sep, "/"))
        if big:
            with open(excl, "a") as f:
                for b in big:
                    f.write("/" + b + "\n")

        run(g + ["add", "-A", "."], env=env, cwd=src)
        staged = run(g + ["ls-files", "--cached"], env=env, cwd=src).stdout.splitlines()
        if not staged:
            raise SystemExit("LOI: khong co file nao de sao luu (thu muc rong?)")
        keys_left = [s for s in staged if re.search(r"\.(jks|keystore|p12|pk8)$", s, re.I)]
        tree = run(g + ["write-tree"], env=env, cwd=src).stdout.strip()

        src_tree = tree
        prefix = "source/%s/" % a.game
        when = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=7))).strftime("%Y-%m-%d %H:%M")   # gio Viet Nam
        idx_env = dict(env)
        idx_env["GIT_INDEX_FILE"] = os.path.join(tmp, "index-main")
        os.makedirs(os.path.join(tmp, "wt"))
        gd = ["git", "--git-dir", gitdir, "--work-tree", os.path.join(tmp, "wt")]   # thu muc rong: khong dung toi file that

        def build_commit():
            """Lay main moi nhat tren GitHub, thay source/<game>/ bang ma nguon moi, them dong vao INDEX.md."""
            parent = None
            if not a.no_push:
                r = run(["git", "-C", dev, "fetch", "--depth=1", a.remote,
                         "+refs/heads/main:refs/remotes/%s/main" % a.remote], check=False)
                if r.returncode == 0:
                    parent = run(["git", "-C", dev, "rev-parse", "refs/remotes/%s/main" % a.remote]).stdout.strip()
            if parent is None:
                p = run(["git", "-C", dev, "rev-parse", "--verify", "-q", "refs/heads/main"], check=False)
                parent = p.stdout.strip() if p.returncode == 0 else None
            if parent:
                run(gd + ["read-tree", parent], env=idx_env)
            else:
                run(gd + ["read-tree", "--empty"], env=idx_env)
            old = run(gd + ["rev-parse", "-q", "--verify", "%s:%s" % (parent, prefix.rstrip("/"))], check=False).stdout.strip() \
                if parent else ""
            if old == src_tree:
                return parent, None
            run(gd + ["rm", "--cached", "-r", "-q", "--ignore-unmatch", prefix.rstrip("/")], env=idx_env)
            run(gd + ["read-tree", "--prefix=" + prefix, src_tree], env=idx_env)
            # INDEX.md: bang cac lan sao luu (moi nhat o tren)
            idx = ""
            if parent:
                r = run(gd + ["show", "%s:source/INDEX.md" % parent], check=False)
                idx = r.stdout if r.returncode == 0 else ""
            head = ("# Sao lưu mã nguồn\n\nMỗi dòng là một lần sao lưu (mới nhất ở trên). Bấm tên game để xem lịch sử,"
                    " chọn lần sao lưu → Browse files → Code → Download ZIP để lấy đúng phiên bản đó.\n\n"
                    "| Ngày giờ (VN) | Game | Phiên bản | Số file | Ghi chú |\n| --- | --- | --- | --- | --- |\n")
            rows = [l for l in idx.splitlines() if l.startswith("| 20")]
            note = a.note.replace("|", "/").replace("\n", " ")
            rows.insert(0, "| %s | [%s](https://github.com/%s/%s/commits/main/source/%s) | %s | %d | %s |"
                        % (when, a.game, owner, name, a.game, a.version, len(staged), note))
            blob = subprocess.run(gd + ["hash-object", "-w", "--stdin"], input=head + "\n".join(rows) + "\n",
                                  stdout=subprocess.PIPE, text=True, check=True).stdout.strip()
            run(gd + ["update-index", "--add", "--cacheinfo", "100644,%s,source/INDEX.md" % blob], env=idx_env)
            new_tree = run(gd + ["write-tree"], env=idx_env).stdout.strip()
            msg = "Sao luu ma nguon %s v%s (%s, %d file)" % (a.game, a.version, when, len(staged))
            if a.note:
                msg += "\n\n" + a.note
            c = run(gd + ["commit-tree", new_tree, "-m", msg] + (["-p", parent] if parent else []), env=env).stdout.strip()
            return parent, c

        parent, commit = build_commit()
        if commit is None:
            print("Ma nguon %s v%s giong het lan sao luu truoc: khong tao commit moi." % (a.game, a.version))
            commit = parent
        else:
            print("Da tao commit %s: source/%s/ (%d file)" % (commit[:12], a.game, len(staged)))

        if big:
            print("CANH BAO: bo qua %d file tren 95 MB (GitHub chan): %s" % (len(big), ", ".join(big)))
        if keys_left:
            print("Luu y: co luu khoa ky APK: " + ", ".join(keys_left))
        elif not a.include_keys:
            print("Khoa ky APK (*.jks, *.keystore) khong duoc luu. Them --include-keys neu muon luu.")

        if a.no_push:
            run(["git", "-C", dev, "update-ref", "refs/heads/main", commit])
            print("(--no-push) chua day len GitHub.")
        elif commit != parent:
            for attempt in (1, 2):
                r = run(["git", "-C", dev, "-c", "push.negotiate=true", "push", a.remote,
                         "%s:refs/heads/main" % commit], check=False)
                if r.returncode == 0:
                    break
                if attempt == 1 and ("rejected" in r.stderr or "fetch first" in r.stderr or "non-fast-forward" in r.stderr):
                    print("Kho vua co thay doi khac, lay ban moi nhat roi ghep lai...")
                    parent, commit = build_commit()
                    if commit is None:
                        commit = parent
                        break
                    continue
                raise SystemExit("LOI: day len GitHub that bai:\n" + r.stderr.strip())
            print("Da day len GitHub.")
        base = "https://github.com/%s/%s" % (owner, name)
        print("  lich su %-8s: %s/commits/main/source/%s" % (a.game, base, a.game))
        print("  ma nguon       : %s/tree/main/source/%s" % (base, a.game))
        print("  tai lan nay    : %s/archive/%s.zip" % (base, commit))
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    main()
