#!/usr/bin/env python3
"""Draws Graphti's icon: a G made of LCD dots sitting in the first quadrant of graph
axes drawn the way the calculator draws them (one-dot lines with tick marks).
Writes icon.svg and icon.png at the repo root and the Android adaptive-icon drawables.
Run from the repo root:  python3 tools/make_icon.py
"""
import pathlib
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
GLASS, DOT = "#B7C2A8", "#1F251B"
S, PX, CELL = 512, 16, 36                # artwork size, axis dot pitch, G dot pitch
G = [".#####.", "##...##", "##.....", "##.....", "##..###", "##...##", "##...##", ".#####."]
AX, AY = 8, 25                           # y-axis column and x-axis row, in axis dots

def squares():
    """Every dot as (x, y, size) in a 512 x 512 space, the gap already taken off."""
    n = S // PX
    pts = set()
    for i in range(3, n - 3):
        pts |= {(i, AY), (AX, i)}
        if (i - AX) % 4 == 0 and i != AX: pts |= {(i, AY - 1), (i, AY + 1)}
        if (i - AY) % 4 == 0 and i != AY: pts |= {(AX - 1, i), (AX + 1, i)}
    out = [(c * PX + PX * .09, r * PX + PX * .09, PX * .82) for c, r in sorted(pts)]
    left, right = (AX + 2) * PX, (n - 3) * PX          # the first quadrant
    top, bottom = 3 * PX, (AY - 1) * PX
    gx = (left + right - 7 * CELL) / 2
    gy = (top + bottom - 8 * CELL) / 2
    out += [(gx + c * CELL + CELL * .07, gy + r * CELL + CELL * .07, CELL * .86)
            for r, line in enumerate(G) for c, ch in enumerate(line) if ch == "#"]
    return out

def placed(size, margin):
    k = (size - 2 * margin) / S
    return [(margin + x * k, margin + y * k, s * k) for x, y, s in squares()]

def svg(size=512):
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" width="{size}" height="{size}">',
           f'<rect width="{size}" height="{size}" rx="{size * .22:.1f}" fill="{GLASS}"/>']
    for x, y, s in placed(size, 0): out.append(f'<rect x="{x:.2f}" y="{y:.2f}" width="{s:.2f}" height="{s:.2f}" fill="{DOT}"/>')
    out.append("</svg>")
    return "\n".join(out) + "\n"

def png(path, size=512):
    sc = 4
    im = Image.new("RGBA", (size * sc, size * sc), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, size * sc - 1, size * sc - 1], radius=int(size * .22 * sc), fill=GLASS)
    for x, y, s in placed(size, 0): d.rectangle([x * sc, y * sc, (x + s) * sc, (y + s) * sc], fill=DOT)
    im.resize((size, size), Image.LANCZOS).save(path)

def vector(color):
    # adaptive icon foreground: 108 x 108, the artwork inside the 66 unit safe zone
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
    d = "".join(f"M{x:.2f},{y:.2f}h{s:.2f}v{s:.2f}h-{s:.2f}z" for x, y, s in placed(108, 21))
    out.append(f'    <path android:fillColor="{color}" android:pathData="{d}"/>')
    out.append("</vector>")
    return "\n".join(out) + "\n"

(ROOT / "icon.svg").write_text(svg())
png(ROOT / "icon.png")
res = ROOT / "app/src/main/res"
(res / "drawable/ic_launcher_foreground.xml").write_text(vector(DOT))
(res / "drawable/ic_launcher_monochrome.xml").write_text(vector("#FFFFFF"))
adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/icon_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''
(res / "mipmap-anydpi-v26/ic_launcher.xml").write_text(adaptive)
print("icon written")
