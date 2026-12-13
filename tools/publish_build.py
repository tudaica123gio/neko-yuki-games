#!/usr/bin/env python3
"""Đưa bản chơi (APK / JAR / EXE) lên trang Phát hành (Releases) của một kho game trên GitHub.

Không cần gửi file nặng qua chat: file được đẩy lên GitHub, người chơi tải bằng đường link cố định
    https://github.com/<chủ>/<kho>/releases/latest/download/<tên file>

Cách làm:
  1. File nào trên 95 MB thì cắt thành các phần .part000, .part001... (GitHub chặn file trên 100 MB).
  2. Tạo một commit riêng (không lẫn vào lịch sử nhánh main) gồm builds/, release.txt, notes.md,
     join_release.sh và .github/workflows/publish.yml, rồi đẩy đè lên nhánh "upload".
  3. GitHub Actions trong kho tự ghép lại, kiểm SHA-256, tạo/cập nhật bản phát hành v<phiên bản>.
     Mỗi lần đẩy đè nên kho không phình to dần theo số lần phát hành.

Cách chạy (trong thư mục kho game đã clone):
    python3 tools/publish_build.py --repo ../fnaf-java --version 4.8 --title "FNaF Java v4.8" \
        --notes ghichu.md  FNaF.apk:FNaF-Java-NekoYuki.apk  FNaF.jar:FNaF-Java-NekoYuki.jar

Nếu nơi chạy lệnh không cho đẩy nhánh "upload" (lỗi 403), tải file lên trang Releases của kho bằng trình duyệt.

Mỗi file viết dạng  <đường dẫn>[:<tên trên trang phát hành>]. Giữ tên trên trang phát hành cố định giữa
các phiên bản để đường link "latest/download" trong README luôn trỏ đúng bản mới nhất.
"""

import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
RELEASE_DIR = os.path.join(os.path.dirname(HERE), "shared", "release")
NAME_RE = re.compile(r"^[A-Za-z0-9._-]+$")


def git(repo, *args, env=None, capture=True):
    r = subprocess.run(["git", "-C", repo] + list(args), env=env,
                       stdout=subprocess.PIPE if capture else None, stderr=subprocess.PIPE, text=True)
    if r.returncode != 0:
        raise SystemExit("LOI git %s: %s" % (" ".join(args), r.stderr.strip()))
    return (r.stdout or "").strip()


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def owner_repo(url):
    path = url.rstrip("/")
    if path.endswith(".git"):
        path = path[:-4]
    parts = re.split(r"[/:]", path)
    return parts[-2], parts[-1]


def main():
    ap = argparse.ArgumentParser(description="Đưa bản chơi lên GitHub Releases")
    ap.add_argument("--repo", required=True, help="thư mục kho game đã clone (có remote origin)")
    ap.add_argument("--version", required=True, help="phiên bản, ví dụ 4.8")
    ap.add_argument("--title", help="tiêu đề bản phát hành (mặc định: <tên kho> v<phiên bản>)")
    ap.add_argument("--notes", help="file ghi chú thay đổi (markdown)")
    ap.add_argument("--part-mb", type=float, default=95.0, help="cắt file lớn hơn mức này (MB)")
    ap.add_argument("--remote", default="origin")
    ap.add_argument("--no-push", action="store_true", help="chỉ tạo commit, không đẩy (để kiểm thử)")
    ap.add_argument("files", nargs="+", help="<đường dẫn>[:<tên trên trang phát hành>]")
    a = ap.parse_args()

    if not re.match(r"^[0-9A-Za-z._-]+$", a.version):
        raise SystemExit("LOI: phien ban chi gom chu, so, dau cham, gach: " + a.version)
    repo = os.path.abspath(a.repo)
    url = git(repo, "remote", "get-url", a.remote)
    owner, name = owner_repo(url)
    title = a.title or "%s v%s" % (name, a.version)
    if "|" in title or "\n" in title:
        raise SystemExit("LOI: tieu de khong duoc chua | hoac xuong dong")
    part = int(a.part_mb * 1024 * 1024)
    if part >= 100 * 1024 * 1024:
        raise SystemExit("LOI: --part-mb phai nho hon 100 (gioi han file cua GitHub)")

    tmp = tempfile.mkdtemp(prefix="nk-upload-")
    try:
        os.makedirs(os.path.join(tmp, "builds"))
        os.makedirs(os.path.join(tmp, ".github", "workflows"))
        lines = ["%s|%s" % (a.version, title)]
        seen = set()
        for spec in a.files:
            path, _, asset = spec.partition(":")
            if os.name == "nt" and len(path) == 1:      # C:\... tren Windows
                path, _, asset = spec[2:].partition(":")
                path = spec[:2] + path
            asset = asset or os.path.basename(path)
            if not os.path.isfile(path):
                raise SystemExit("LOI: khong thay file " + path)
            if not NAME_RE.match(asset):
                raise SystemExit("LOI: ten tren trang phat hanh chi gom chu, so, . _ - : " + asset)
            if asset in seen:
                raise SystemExit("LOI: trung ten " + asset)
            seen.add(asset)
            size = os.path.getsize(path)
            sha = sha256_file(path)
            if size <= part:
                shutil.copyfile(path, os.path.join(tmp, "builds", asset))
                n = 0
            else:
                n = 0
                with open(path, "rb") as f:
                    while True:
                        chunk = f.read(part)
                        if not chunk:
                            break
                        with open(os.path.join(tmp, "builds", "%s.part%03d" % (asset, n)), "wb") as o:
                            o.write(chunk)
                        n += 1
            lines.append("%s|%d|%s|%d" % (asset, size, sha, n))
            print("  %-34s %7.1f MB  %s%s" % (asset, size / 1048576.0, sha[:16],
                                              "  (%d phan)" % n if n else ""))
        with open(os.path.join(tmp, "release.txt"), "w") as f:
            f.write("\n".join(lines) + "\n")
        notes = "Bản phát hành %s." % title
        if a.notes:
            with open(a.notes, encoding="utf-8") as f:
                notes = f.read().strip()
        with open(os.path.join(tmp, "notes.md"), "w", encoding="utf-8") as f:
            f.write(notes + "\n")
        shutil.copyfile(os.path.join(RELEASE_DIR, "join_release.sh"), os.path.join(tmp, "join_release.sh"))
        shutil.copyfile(os.path.join(RELEASE_DIR, "publish.yml"),
                        os.path.join(tmp, ".github", "workflows", "publish.yml"))

        # commit mo coi (khong cha) bang chi muc tam: khong dung toi thu muc lam viec cua kho
        env = dict(os.environ)
        env["GIT_INDEX_FILE"] = os.path.join(tmp, ".nk-index")
        env.setdefault("GIT_AUTHOR_NAME", "Neko Yuki")
        env.setdefault("GIT_AUTHOR_EMAIL", "tudaica123gio@users.noreply.github.com")
        env.setdefault("GIT_COMMITTER_NAME", env["GIT_AUTHOR_NAME"])
        env.setdefault("GIT_COMMITTER_EMAIL", env["GIT_AUTHOR_EMAIL"])
        work = ["--git-dir", os.path.join(repo, ".git"), "--work-tree", tmp]
        for p in ("builds", "release.txt", "notes.md", "join_release.sh", ".github"):
            subprocess.run(["git"] + work + ["add", "-f", p], env=env, check=True)
        tree = subprocess.run(["git"] + work + ["write-tree"], env=env, check=True,
                              stdout=subprocess.PIPE, text=True).stdout.strip()
        commit = subprocess.run(["git"] + work + ["commit-tree", tree, "-m", "Phat hanh " + title],
                                env=env, check=True, stdout=subprocess.PIPE, text=True).stdout.strip()
        git(repo, "update-ref", "refs/heads/upload", commit)
        print("Da tao commit phat hanh %s tren nhanh upload" % commit[:12])
        if not a.no_push:
            git(repo, "-c", "push.negotiate=true", "push", "-f", a.remote, "upload:upload", capture=False)
            print("Da day len GitHub. Trang phat hanh se san sang sau khoang 1-2 phut:")
        else:
            print("(--no-push) Chua day. Duong tai sau khi day:")
        print("  https://github.com/%s/%s/releases/tag/v%s" % (owner, name, a.version))
        for spec in a.files:
            path, _, asset = spec.partition(":")
            print("  https://github.com/%s/%s/releases/latest/download/%s" % (owner, name, asset or os.path.basename(path)))
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    main()
