#!/usr/bin/env python3
"""Minimal zipalign: rewrites an APK so stored entries (resources.arsc) are 4-byte aligned."""
import struct
import sys
import zipfile


def extra_for(pos, name_len, align=4):
    # total extra length E with a valid padding field: id(2) size(2) data(E-4)
    base = pos + 30 + name_len + 4
    pad = (align - (base % align)) % align
    return b"\x00\x00" + struct.pack("<H", pad) + b"\x00" * pad


def main(src, dst):
    zin = zipfile.ZipFile(src)
    out = zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED)
    for info in zin.infolist():
        data = zin.read(info.filename)
        zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        zi.external_attr = info.external_attr
        zi.create_system = info.create_system
        stored = info.compress_type == zipfile.ZIP_STORED
        zi.compress_type = zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED
        if stored:
            pos = out.fp.tell()
            zi.extra = extra_for(pos, len(zi.filename.encode("utf-8")))
        out.writestr(zi, data)
    out.close()
    zin.close()


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
    print("aligned ->", sys.argv[2])
