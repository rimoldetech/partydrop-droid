#!/usr/bin/env python3
"""Checks that copyparty_runner.py makes Pillow refuse everything but the
common image types, going by content and not by name.

Needs Pillow, the version the app gets. Run it from anywhere:
    python3 tools/test_image_types.py
"""

import io
import os
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE, os.path.join(HERE, "..", "app", "src", "main", "python")]

import copyparty_runner  # noqa: E402
import make_test_images  # noqa: E402
from PIL import Image, UnidentifiedImageError  # noqa: E402


def opens(source):
    """The type Pillow says it is after reading all of it, or None."""
    try:
        with Image.open(source) as im:
            im.load()
            return im.format
    except UnidentifiedImageError:
        return None


failed = []


def check(what, got, want):
    print(f"{'ok' if got == want else 'FAIL'}: {what}: {got}")
    if got != want:
        failed.append(what)


with tempfile.TemporaryDirectory() as folder:
    make_test_images.write_all(folder)
    path = {name: os.path.join(folder, name) for name in make_test_images.IMAGES}

    # Otherwise a broken test file would look like a refused one.
    check("before, psd.png", opens(path["psd.png"]), "PSD")
    check("before, bmp.png", opens(path["bmp.png"]), "BMP")

    copyparty_runner.limit_image_types()
    # copyparty gets it this way.
    from PIL import Image

    check("photo.png", opens(path["photo.png"]), "PNG")
    check("psd.png", opens(path["psd.png"]), None)
    check("bmp.png", opens(path["bmp.png"]), None)

    photo = Image.new("RGB", (32, 32), "red")
    for kind in ("JPEG", "GIF", "WEBP"):
        f = io.BytesIO()
        photo.save(f, kind)
        check(kind, opens(io.BytesIO(f.getvalue())), kind)
    f = io.BytesIO()
    photo.save(f, "MPO", save_all=True, append_images=[photo])
    check("MPO", opens(io.BytesIO(f.getvalue())), "MPO")
    f = io.BytesIO()
    photo.save(f, "TIFF")
    check("TIFF", opens(io.BytesIO(f.getvalue())), None)

sys.exit(1 if failed else 0)
