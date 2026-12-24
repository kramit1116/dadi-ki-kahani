#!/usr/bin/env python3
"""Puts several screenshots side by side to look at them together: ci/sheet.py out.png a.png b.png ..."""
import sys
from PIL import Image

pictures = [Image.open(p).convert("RGB") for p in sys.argv[2:]]
w = max(p.width for p in pictures)
h = max(p.height for p in pictures)
sheet = Image.new("RGB", (w * len(pictures) + 20 * (len(pictures) - 1), h), "white")
for i, p in enumerate(pictures):
    sheet.paste(p, (i * (w + 20), 0))
sheet.thumbnail((1900, 1900))
sheet.save(sys.argv[1])
