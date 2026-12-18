"""Draws icon.png (48x48 pixel art): a cracked, dried-out collection log
with yellow overhead '...'.

Run from the repo root: python tools/make_icon.py
"""
from PIL import Image, ImageDraw

img = Image.new("RGBA", (48, 48), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

OUT = (24, 20, 14, 255)
BROWN = (120, 72, 38, 255)
LIGHT = (156, 98, 54, 255)
DARK = (84, 48, 24, 255)
GOLD = (226, 182, 64, 255)
PAGES = (232, 220, 186, 255)
YELLOW = (255, 255, 0, 255)
SHADOW = (0, 0, 0, 255)

# Book: outline, page edges, cover, spine, top highlight
d.rectangle((9, 13, 40, 44), fill=OUT)
d.rectangle((12, 15, 39, 42), fill=PAGES)
d.rectangle((10, 14, 36, 41), fill=BROWN)
d.rectangle((10, 14, 13, 41), fill=DARK)
d.line((14, 14, 36, 14), fill=LIGHT)

# Gold title label
d.rectangle((17, 19, 33, 27), fill=OUT)
d.rectangle((18, 20, 32, 26), fill=GOLD)
d.line((20, 23, 30, 23), fill=DARK)

# Dry cracks across the cover
for a, b in (((15, 30), (19, 33)), ((19, 33), (18, 37)), ((19, 33), (24, 35)),
             ((24, 35), (28, 32)), ((28, 32), (33, 34)), ((24, 35), (25, 40))):
    d.line((a, b), fill=DARK)

# Overhead text '...' in RuneScape yellow with a black drop shadow
for cx in (15, 24, 33):
    d.rectangle((cx - 1, 4, cx + 2, 7), fill=SHADOW)
    d.rectangle((cx - 2, 3, cx + 1, 6), fill=YELLOW)

img.save("icon.png")
print("wrote icon.png")
