#!/usr/bin/env python3
"""Draws Graphti's icon: a parabola made of LCD dots with an amber paint drip at its
vertex (graph + graffiti). Writes icon.svg and icon.png at the repo root and the
Android adaptive-icon drawables. Run from the repo root:  python3 tools/make_icon.py
"""
import pathlib
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
GLASS, DOT, AMBER, BODY = "#B7C2A8", "#1F251B", "#D9962F", "#2A2E35"

# 9 x 9 dot grid: an upward parabola, columns joined so the curve is unbroken
cells = set()
height = [round((c - 4) ** 2 / 2) for c in range(9)]            # 8 4 2 0 0 0 2 4 8
row = [8 - h for h in height]
for c in range(9):
    cells.add((c, row[c]))
    if c < 8:
        a, b = sorted((row[c], row[c + 1]))
        for r in range(a + 1, b): cells.add((c if row[c] < row[c + 1] else c + 1, r))
cells -= {(3, 8), (5, 8)}                                        # keep the vertex a single dot wide
cells |= {(3, 7), (5, 7)}

def layout(size, margin):
    """Grid origin and cell size for a square icon of `size` with `margin` clear space."""
    cell = (size - 2 * margin) / 11.0                            # 9 columns plus a column of air each side
    return margin + cell, margin + cell * 0.2, cell

def shapes(size, margin):
    ox, oy, cell = layout(size, margin)
    dots = [(ox + c * cell + cell * .07, oy + r * cell + cell * .07, cell * .86) for c, r in sorted(cells)]
    vx = ox + 4 * cell
    drip = (vx + cell * .07, oy + 8 * cell + cell * .07, cell * .86, cell * 2.0)   # x, y, w, h, rounded bottom
    return dots, drip

def svg(size=512, margin=64, background=True):
    dots, drip = shapes(size, margin)
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" width="{size}" height="{size}">']
    if background: out.append(f'<rect width="{size}" height="{size}" rx="{size * .22:.1f}" fill="{GLASS}"/>')
    x, y, w, h = drip
    out.append(f'<rect x="{x:.2f}" y="{y:.2f}" width="{w:.2f}" height="{h:.2f}" rx="{w / 2:.2f}" fill="{AMBER}"/>')
    for x, y, s in dots: out.append(f'<rect x="{x:.2f}" y="{y:.2f}" width="{s:.2f}" height="{s:.2f}" fill="{DOT}"/>')
    out.append('</svg>')
    return "\n".join(out) + "\n"

def png(path, size=512, margin=64):
    scale = 4
    im = Image.new("RGBA", (size * scale, size * scale), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, size * scale - 1, size * scale - 1], radius=int(size * .22 * scale), fill=GLASS)
    dots, drip = shapes(size, margin)
    x, y, w, h = [v * scale for v in drip]
    d.rounded_rectangle([x, y, x + w, y + h], radius=w / 2, fill=AMBER)
    for x, y, s in dots: d.rectangle([x * scale, y * scale, (x + s) * scale, (y + s) * scale], fill=DOT)
    im.resize((size, size), Image.LANCZOS).save(path)

def vector(color_dot, color_drip):
    # adaptive icon foreground: 108 x 108 with the artwork inside the 66 unit safe zone
    dots, drip = shapes(108, 24)
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
    x, y, w, h = drip; r = w / 2
    out.append(f'    <path android:fillColor="{color_drip}" android:pathData="M{x:.2f},{y:.2f}h{w:.2f}v{h - r:.2f}a{r:.2f},{r:.2f} 0 0 1 -{w:.2f},0z"/>')
    d = "".join(f"M{x:.2f},{y:.2f}h{s:.2f}v{s:.2f}h-{s:.2f}z" for x, y, s in dots)
    out.append(f'    <path android:fillColor="{color_dot}" android:pathData="{d}"/>')
    out.append('</vector>')
    return "\n".join(out) + "\n"

(ROOT / "icon.svg").write_text(svg())
png(ROOT / "icon.png")
res = ROOT / "app/src/main/res"
(res / "drawable/ic_launcher_foreground.xml").write_text(vector(DOT, AMBER))
(res / "drawable/ic_launcher_monochrome.xml").write_text(vector("#FFFFFF", "#FFFFFF"))
adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/icon_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''
(res / "mipmap-anydpi-v26/ic_launcher.xml").write_text(adaptive)
print("icon written")
