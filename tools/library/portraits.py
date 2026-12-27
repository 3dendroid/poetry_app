"""Cuts the authors' portraits listed in portraits.tsv out of Wikimedia Commons pictures.

Usage: portraits.py <folder for the originals> <assets folder>

Columns of portraits.tsv: author, file on Commons, licence, artist, crop. The crop is the left edge, the top edge
and the width as fractions of the picture's width, height and width; the height follows from the 3:4 ratio.
"""
import hashlib
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image, ImageOps

HERE = Path(__file__).parent
SIZE = (300, 400)


def file_name(author):
    """The same as "%08x".format(author.hashCode()) in Portrait.kt."""
    code = 0
    for char in author:
        code = (code * 31 + ord(char)) & 0xFFFFFFFF
    return f"{code:08x}.webp"


def read_list():
    lines = (HERE / "portraits.tsv").read_text("utf-8").splitlines()
    return [line.split("\t") for line in lines]


def original(folder, file):
    name = file.replace(" ", "_")
    path = folder / name
    if not path.exists():
        digest = hashlib.md5(name.encode()).hexdigest()
        url = f"https://upload.wikimedia.org/wikipedia/commons/{digest[0]}/{digest[:2]}/{urllib.parse.quote(name)}"
        request = urllib.request.Request(url, headers={"User-Agent": "naizust-builder/1.0 (https://github.com/3dendroid/poetry_app)"})
        path.write_bytes(urllib.request.urlopen(request, timeout=60).read())
        time.sleep(1)
    return Image.open(path)


def cut(picture, crop):
    """Old photographs have different tints, so all portraits are made grey."""
    left, top, width = (float(x) for x in crop.split())
    x, y, w = left * picture.width, top * picture.height, width * picture.width
    box = (x, y, x + w, y + w * SIZE[1] / SIZE[0])
    grey = picture.convert("RGB").crop(tuple(round(v) for v in box)).convert("L")
    return ImageOps.autocontrast(grey.resize(SIZE, Image.LANCZOS), cutoff=0.5)


if __name__ == "__main__":
    originals, out = Path(sys.argv[1]), Path(sys.argv[2]) / "portraits"
    originals.mkdir(exist_ok=True)
    out.mkdir(exist_ok=True)
    portraits = read_list()
    for author, file, _, _, crop in portraits:
        cut(original(originals, file), crop).save(out / file_name(author), quality=80, method=6)
    credits = ["Портреты обрезаны и сделаны чёрно-белыми. Исходники на Wikimedia Commons (commons.wikimedia.org):"]
    for author, file, licence, artist, _ in portraits:
        link = " (creativecommons.org/licenses/by-sa/3.0)" if licence == "CC BY-SA 3.0" else ""
        credits.append(f"{author}: {file}. {artist or 'автор неизвестен'}. {licence}{link}")
    (out / "credits.txt").write_text("\n".join(credits) + "\n", "utf-8")
