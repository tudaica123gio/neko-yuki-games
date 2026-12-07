#!/usr/bin/env python3
"""Mã hoá tài nguyên Neko Yuki (phía đóng gói). Khớp từng byte với shared/crypt/NekoCrypt.java.

Dòng khoá = SHA-256( key || nonce[8] || so_khoi[4] ), XOR với dữ liệu (CTR).
Dùng để tạo gói .nbx mà NekoBox.java đọc được.
"""

import hashlib
import struct


def derive_key(passphrase, salt):
    return hashlib.sha256(passphrase.encode("utf-8") + salt).digest()


def crypt(key, nonce8, data):
    out = bytearray(data)
    i = 0
    off = 0
    n = len(out)
    while off < n:
        block = hashlib.sha256(key + nonce8 + struct.pack(">I", i)).digest()
        m = min(32, n - off)
        for j in range(m):
            out[off + j] ^= block[j]
        off += m
        i += 1
    return bytes(out)


def nonce(value):
    return struct.pack(">Q", value & 0xFFFFFFFFFFFFFFFF)


def tag16(data):
    return hashlib.sha256(data).digest()[:16]


def build_box(game, entries, passphrase, salt):
    """entries: danh sách (ten, bytes). Trả về toàn bộ byte của file .nbx."""
    salt = bytes(salt)
    if len(salt) != 16:
        raise ValueError("salt phai 16 byte")
    key = derive_key(passphrase, salt)
    lines = ["NBOX1|%s|%d" % (game, len(entries))]
    body = bytearray()
    for idx, (name, raw) in enumerate(entries):
        if "\t" in name or "\n" in name:
            raise ValueError("ten tai nguyen khong duoc chua tab/xuong dong: " + name)
        lines.append("%s\t%d\t%s" % (name, len(raw), tag16(raw).hex()))
        body += crypt(key, nonce(idx + 1), raw)
    dir_plain = ("\n".join(lines)).encode("utf-8")
    dir_ct = crypt(key, nonce(0), dir_plain)
    out = bytearray()
    out += b"NBX1"
    out += salt
    out += b"\x01"
    out += struct.pack(">I", len(dir_ct))
    out += dir_ct
    out += body
    return bytes(out)
