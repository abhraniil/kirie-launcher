#!/usr/bin/env python3
"""Puts each folder of pictures on one sheet and prints it as base64 lines: PIC <folder> <data>."""
import base64
import io
import sys
from pathlib import Path

from PIL import Image

HEIGHT = 700
MAX_WIDTH = 3000

for folder in sorted(p for p in Path(sys.argv[1]).iterdir() if p.is_dir()):
    pictures = []
    for file in sorted(folder.glob("*.png")):
        image = Image.open(file).convert("RGB")
        height = min(HEIGHT, image.height)
        pictures.append(image.resize((image.width * height // image.height, height), Image.LANCZOS))
    if not pictures:
        continue
    width, height = pictures[0].width + 16, pictures[0].height + 16
    columns = max(1, MAX_WIDTH // width)
    rows = -(-len(pictures) // columns)
    sheet = Image.new("RGB", (width * min(columns, len(pictures)), height * rows), (120, 125, 135))
    for i, picture in enumerate(pictures):
        sheet.paste(picture, (i % columns * width + 8, i // columns * height + 8))
    data = io.BytesIO()
    sheet.save(data, "JPEG", quality=82)
    text = base64.b64encode(data.getvalue()).decode()
    for start in range(0, len(text), 4000):
        print("PIC", folder.name, text[start:start + 4000])
