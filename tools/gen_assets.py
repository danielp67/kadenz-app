#!/usr/bin/env python3
"""
Génère les assets vectoriels de la DA KADENZ (logo, icône, fond topographique, badges de ligues, icônes)
en VectorDrawable Android, + un aperçu PNG pour vérifier le rendu.

Usage : python3 tools/gen_assets.py [dossier_res] [apercu.png]
Les formes sont définies une seule fois (listes de polygones) puis écrites en XML Android ET dessinées avec Pillow.
"""
import math
import os
import random
import sys

RES = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res"
PREVIEW = sys.argv[2] if len(sys.argv) > 2 else "/tmp/da_preview.png"

WHITE = "#F5EFE6"     # blanc chaud du logo de la DA
TEAL = "#00E5C6"
CORAL = "#FF3D6E"
GOLD = "#FFC93C"
BG = "#0A0B1F"
SURFACE = "#14133B"


# ------------------------------------------------------------------ géométrie

def rect(x0, y0, x1, y1):
    return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def para(xt0, xt1, yt, xb0, xb1, yb):
    """Parallélogramme à bords haut/bas horizontaux (traits diagonaux coupés net, comme dans la DA)."""
    return [(xt0, yt), (xt1, yt), (xb1, yb), (xb0, yb)]


def ellipse_half(cx, cy, a, b, n=28):
    """Demi-ellipse de droite, de haut en bas."""
    return [(cx + a * math.cos(math.radians(-90 + 180 * i / n)), cy + b * math.sin(math.radians(-90 + 180 * i / n)))
            for i in range(n + 1)]


class Shape:
    def __init__(self, polys, color, even_odd=False):
        self.polys, self.color, self.even_odd = polys, color, even_odd


def letter_K(x0, y0, H, t, W, arm=WHITE, leg=WHITE, stem=WHITE, accent=None):
    yb = y0 + H
    ym = y0 + H * 0.52
    w = t * 1.2
    shapes = [Shape([rect(x0, y0, x0 + t, yb)], stem),
              Shape([[(x0 + t, ym + t * 0.55), (x0 + t + w, ym + t * 0.55), (x0 + W, y0), (x0 + W - w, y0)]], arm),
              Shape([[(x0 + t + t * 0.25, ym - t * 0.1), (x0 + t + t * 0.25 + w, ym - t * 0.1), (x0 + W, yb), (x0 + W - w, yb)]], leg)]
    if accent:
        shapes.append(Shape([[(x0 + t, yb), (x0 + t + t * 1.15, yb), (x0 + t, yb - t * 1.25)]], accent))
    return shapes


def letter_A(x0, y0, H, t, W):
    yb = y0 + H
    xc = x0 + W / 2
    w = t * 1.2
    return [
        Shape([[(x0, yb), (x0 + w, yb), (xc + w / 2 - 1, y0), (xc - w / 2, y0)]], WHITE),
        Shape([[(x0 + W - w, yb), (x0 + W, yb), (xc + w / 2, y0), (xc - w / 2 + 1, y0)]], WHITE),
        Shape([[(xc - W * 0.12, yb), (xc + W * 0.12, yb), (xc, yb - H * 0.2)]], TEAL),
    ]


def letter_D(x0, y0, H, t, W):
    yb = y0 + H
    ym = y0 + H / 2
    L = W * 0.28
    a, b = W - L, H / 2
    outer = [(x0, y0), (x0 + L, y0)] + ellipse_half(x0 + L, ym, a, b) + [(x0 + L, yb), (x0, yb)]
    ai, bi = a - t, b - t
    inner = [(x0 + t, y0 + t), (x0 + L, y0 + t)] + ellipse_half(x0 + L, ym, ai, bi) + [(x0 + L, yb - t), (x0 + t, yb - t)]
    return [Shape([outer, inner], WHITE, even_odd=True)]


def letter_E(x0, y0, H, t, W):
    yb = y0 + H
    ym = y0 + H / 2
    return [Shape([rect(x0, y0, x0 + t, yb), rect(x0, y0, x0 + W, y0 + t),
                   rect(x0, ym - t / 2, x0 + W * 0.84, ym + t / 2), rect(x0, yb - t, x0 + W, yb)], WHITE)]


def letter_N(x0, y0, H, t, W):
    yb = y0 + H
    w = t * 1.25
    return [Shape([rect(x0, y0, x0 + t, yb), rect(x0 + W - t, y0, x0 + W, yb),
                   [(x0, y0), (x0 + w, y0), (x0 + W, yb), (x0 + W - w, yb)]], WHITE)]


def letter_Z(x0, y0, H, t, W):
    yb = y0 + H
    w = t * 1.25
    return [
        Shape([rect(x0, y0, x0 + W, y0 + t),
               [(x0 + W - w, y0 + t), (x0 + W, y0 + t), (x0 + w, yb - t), (x0, yb - t)],
               rect(x0, yb - t, x0 + W * 0.56, yb)], WHITE),
        Shape([[(x0 + W * 0.50, yb), (x0 + W * 0.50 + t * 0.8, yb - t), (x0 + W + 10, yb - t), (x0 + W - t * 0.6 + 4, yb)]], TEAL),
    ]


def wordmark():
    H, t, y0, gap = 150, 24, 28, 46
    spec = [(letter_K, 100), (letter_A, 120), (letter_D, 105), (letter_E, 85), (letter_N, 110), (letter_Z, 100)]
    x = 22
    shapes = []
    for fn, W in spec:
        shapes += (letter_K(x, y0, H, t, W) if fn is letter_K else fn(x, y0, H, t, W))
        x += W + gap
    return shapes, (x - gap + 24, 206)


def icon_k():
    """K de l'icône de l'app : tige et bras blancs, jambe corail, petit triangle teal, centré dans la zone sûre (108 dp)."""
    H, t, W = 46, 8.5, 36
    x0, y0 = 54 - W / 2 - 1, 54 - H / 2
    return letter_K(x0, y0, H, t, W, arm=WHITE, leg=CORAL, stem=WHITE, accent=TEAL), (108, 108)


# ------------------------------------------------------------------ écriture Android

def f(v):
    return ("%.1f" % v).rstrip("0").rstrip(".")


def path_data(polys):
    out = []
    for poly in polys:
        out.append("M" + " L".join("%s,%s" % (f(x), f(y)) for x, y in poly) + " Z")
    return " ".join(out)


def write_vector(path, shapes, size_vp, size_dp):
    w, h = size_vp
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             '<!-- Généré par tools/gen_assets.py : ne pas modifier à la main -->',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="%sdp" android:height="%sdp"' % (f(size_dp[0]), f(size_dp[1])),
             '    android:viewportWidth="%s" android:viewportHeight="%s">' % (f(w), f(h))]
    for s in shapes:
        fill = ' android:fillType="evenOdd"' if s.even_odd else ""
        lines.append('    <path android:fillColor="%s"%s' % (s.color, fill))
        lines.append('        android:pathData="%s"/>' % path_data(s.polys))
    lines.append("</vector>")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w", encoding="utf-8").write("\n".join(lines) + "\n")


def write_stroke_icon(name, body, stroke="#F3F1FF", width=2):
    """Icône 24 dp tracée au trait. `body` = liste de pathData."""
    parts = "\n".join('    <path android:strokeColor="%s" android:strokeWidth="%s" android:strokeLineCap="round" '
                      'android:strokeLineJoin="round" android:fillColor="#00000000"\n        android:pathData="%s"/>' % (stroke, width, d)
                      for d in body)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par tools/gen_assets.py -->\n'
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n'
           + parts + "\n</vector>\n")
    open(os.path.join(RES, "drawable", name + ".xml"), "w", encoding="utf-8").write(xml)


# ------------------------------------------------------------------ fond topographique

def topo_contours(seed=7):
    rnd = random.Random(seed)
    hills = [(70, 150, 120), (300, 330, 150), (110, 600, 130), (290, 740, 90)]
    contours = []
    for cx, cy, rmax in hills:
        p1, p2, p3 = (rnd.uniform(0, 6.28) for _ in range(3))
        a1, a2, a3 = rnd.uniform(0.10, 0.16), rnd.uniform(0.05, 0.10), rnd.uniform(0.02, 0.05)
        level = rmax
        while level > 14:
            pts = []
            for i in range(96):
                th = 2 * math.pi * i / 96
                r = level * (1 + a1 * math.sin(2 * th + p1) + a2 * math.sin(3 * th + p2) + a3 * math.sin(5 * th + p3))
                pts.append((cx + r * math.cos(th) * 1.15, cy + r * math.sin(th)))
            contours.append(pts)
            level -= 17
    return contours


def write_topo(path):
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             '<!-- Fond topographique de la DA (lignes de niveau très discrètes). Généré par tools/gen_assets.py -->',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="360dp" android:height="800dp" android:viewportWidth="360" android:viewportHeight="800">']
    for pts in topo_contours():
        lines.append('    <path android:strokeColor="#16F5EFE6" android:strokeWidth="0.8" android:fillColor="#00000000"')
        lines.append('        android:pathData="%s"/>' % path_data([pts]))
    lines.append("</vector>")
    open(path, "w", encoding="utf-8").write("\n".join(lines) + "\n")


# ------------------------------------------------------------------ badges de ligues

LEAGUES = {  # nom: (contour, face, reflet)
    "bronze": ("#7A4B27", "#B87A45", "#D49A63"),
    "argent": ("#6F7A87", "#B4BDC8", "#DDE3EA"),
    "or": ("#B97A0C", "#FFC93C", "#FFE08A"),
    "platine": ("#0B8479", "#00E5C6", "#7FF5E2"),
    "diamant": ("#4B33A0", "#8B5CF6", "#B79CFB"),
}


def hexagon(cx, cy, r, rot=90):
    return [(cx + r * math.cos(math.radians(rot + 60 * i)), cy + r * math.sin(math.radians(rot + 60 * i))) for i in range(6)]


def league_shapes(colors):
    edge, face, shine = colors
    outer = hexagon(54, 54, 46)
    inner = hexagon(54, 54, 37)
    top = [inner[3], inner[4], (54, 54)]          # facette haute éclairée
    left = [inner[2], inner[3], (54, 54)]
    return [Shape([outer], edge), Shape([inner], face), Shape([top], shine), Shape([left], shine)], (108, 108)


# ------------------------------------------------------------------ aperçu

def preview(items, out):
    from PIL import Image, ImageDraw
    S = 1.0
    W, Hh = 1180, 1000
    img = Image.new("RGB", (W, Hh), BG)
    d = ImageDraw.Draw(img)

    def draw_shapes(shapes, ox, oy, scale, bg=BG):
        for s in shapes:
            if s.even_odd:
                d.polygon([(ox + x * scale, oy + y * scale) for x, y in s.polys[0]], fill=s.color)
                d.polygon([(ox + x * scale, oy + y * scale) for x, y in s.polys[1]], fill=bg)
            else:
                for poly in s.polys:
                    d.polygon([(ox + x * scale, oy + y * scale) for x, y in poly], fill=s.color)

    # fond topo (zone gauche)
    topo = Image.new("RGBA", (360, 800), (0, 0, 0, 0))
    td = ImageDraw.Draw(topo)
    for pts in topo_contours():
        td.line(pts + [pts[0]], fill=(245, 239, 230, 40), width=1)
    img.paste(topo, (20, 20), topo)

    shapes, (vw, vh) = wordmark()
    draw_shapes(shapes, 410, 40, 0.75)
    d.text((410, 20), "logo_wordmark", fill="#8E8CC7")

    # icône d'app
    d.rounded_rectangle((410, 260, 410 + 220, 260 + 220), radius=52, fill=SURFACE)
    sh, _ = icon_k()
    draw_shapes(sh, 410, 260, 220 / 108, bg=SURFACE)
    d.text((410, 240), "ic_launcher_foreground (zone sûre 66/108)", fill="#8E8CC7")

    # petit logo
    draw_shapes(shapes, 700, 330, 0.30)

    # ligues
    x = 410
    for name, colors in LEAGUES.items():
        sh, _ = league_shapes(colors)
        draw_shapes(sh, x, 540, 1.0)
        d.text((x + 28, 650), name, fill="#8E8CC7")
        x += 130

    # contour du texte
    for i, text in enumerate(["Aperçu généré par tools/gen_assets.py", "Fond topographique (gauche), logo, icône, 5 ligues"]):
        d.text((410, 720 + i * 18), text, fill="#8E8CC7")
    img.save(out)


# ------------------------------------------------------------------ main

def main():
    d = os.path.join(RES, "drawable")
    os.makedirs(d, exist_ok=True)
    shapes, vp = wordmark()
    write_vector(os.path.join(d, "logo_wordmark.xml"), shapes, vp, (vp[0] / 2.4, vp[1] / 2.4))
    sh, vp2 = icon_k()
    write_vector(os.path.join(d, "ic_launcher_foreground.xml"), sh, vp2, vp2)
    write_topo(os.path.join(d, "bg_topo.xml"))
    for name, colors in LEAGUES.items():
        sh, vp3 = league_shapes(colors)
        write_vector(os.path.join(d, "league_%s.xml" % name), sh, vp3, (48, 48))

    write_stroke_icon("ic_back", ["M15,5 L8,12 L15,19"], width=2.2)
    write_stroke_icon("ic_menu", ["M4,7 L20,7", "M4,12 L20,12", "M4,17 L20,17"], width=2.2)
    write_stroke_icon("ic_more", ["M12,5.5 L12,5.6", "M12,12 L12,12.1", "M12,18.4 L12,18.5"], width=3.2)
    write_stroke_icon("ic_profile", ["M12,11 A3.6,3.6 0 1,0 12,3.8 A3.6,3.6 0 1,0 12,11 Z",
                                     "M4.5,20.5 C4.5,16.2 8,14.2 12,14.2 C16,14.2 19.5,16.2 19.5,20.5"], width=1.9)
    write_stroke_icon("ic_stats", ["M6,20 L6,12", "M12,20 L12,4.5", "M18,20 L18,9"], width=2.6)
    write_stroke_icon("ic_settings", ["M4,7 L20,7", "M4,17 L20,17", "M9,7 m-2.3,0 a2.3,2.3 0 1,0 4.6,0 a2.3,2.3 0 1,0 -4.6,0",
                                      "M15,17 m-2.3,0 a2.3,2.3 0 1,0 4.6,0 a2.3,2.3 0 1,0 -4.6,0"], width=1.9)
    write_stroke_icon("ic_check", ["M5,12.5 L10,17.5 L19,7"], stroke="#00E5C6", width=2.6)
    # couronne pleine (or)
    crown = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par tools/gen_assets.py -->\n'
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
             '    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n'
             '    <path android:fillColor="#FFC93C" android:pathData="M3,18.5 L2.2,7 L7.6,11.2 L12,4.2 L16.4,11.2 L21.8,7 L21,18.5 Z"/>\n'
             '</vector>\n')
    open(os.path.join(d, "ic_crown.xml"), "w", encoding="utf-8").write(crown)

    preview(None, PREVIEW)
    print("assets écrits dans", RES, "; aperçu :", PREVIEW)


if __name__ == "__main__":
    main()
