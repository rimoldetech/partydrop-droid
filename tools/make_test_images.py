#!/usr/bin/env python3
"""Writes small images for the tests of what the app makes thumbnails of.

photo.png is a normal PNG. The others are valid images of types the app should
refuse, with names that say PNG, since Pillow goes by content.

Usage: tools/make_test_images.py FOLDER
"""

import os
import struct
import sys
import zlib

W, H = 32, 32


def png():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    rows = b"".join(b"\0" + bytes((x * 8, y * 8, 128)[c] for x in range(W) for c in range(3)) for y in range(H))
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(rows))
        + chunk(b"IEND", b"")
    )


def psd():
    head = b"8BPS" + struct.pack(">H6xHIIHH", 1, 3, H, W, 8, 3)
    # No colour table, resources or layers. Then uncompressed pixels.
    return head + struct.pack(">IIIH", 0, 0, 0, 0) + bytes(W * H * 3)


def bmp():
    pixels = bytes(W * H * 3)
    info = struct.pack("<IiiHHIIiiII", 40, W, H, 1, 24, 0, len(pixels), 2835, 2835, 0, 0)
    return b"BM" + struct.pack("<IHHI", 54 + len(pixels), 0, 0, 54) + info + pixels


IMAGES = {"photo.png": png, "psd.png": psd, "bmp.png": bmp}


def write_all(folder):
    os.makedirs(folder, exist_ok=True)
    for name, make in IMAGES.items():
        with open(os.path.join(folder, name), "wb") as f:
            f.write(make())


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(f"usage: {sys.argv[0]} FOLDER")
    write_all(sys.argv[1])
