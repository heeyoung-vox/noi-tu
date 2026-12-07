"""Generate PNG icons with Pillow (dev-time only): python scripts/make-icons.py
Two linked cream tiles (N, T) on a vermilion square; keep the geometry in sync with public/icon.svg."""
from PIL import Image, ImageDraw, ImageFont
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "public")
VERMILION = (200, 65, 43, 255)
BRICK = (125, 38, 22, 255)
CREAM = (251, 244, 228, 255)
INK = (29, 26, 22, 255)


def font(px):
    for name in (
        "georgiab.ttf", "Georgia Bold.ttf", "palab.ttf", "pala.ttf",
        "DejaVuSerif-Bold.ttf", "LiberationSerif-Bold.ttf", "timesbd.ttf",
    ):
        try:
            return ImageFont.truetype(name, px)
        except OSError:
            pass
    return ImageFont.load_default()


def draw(size, rounded, scale):
    """scale < 1 shrinks content into the maskable safe zone."""
    s = 1024  # supersample
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if rounded:
        d.rounded_rectangle((0, 0, s - 1, s - 1), radius=int(s * 96 / 512), fill=VERMILION)
    else:
        d.rectangle((0, 0, s, s), fill=VERMILION)
    c = s / 2

    def p(v):  # 512-space -> pixels, scaled about centre
        return c + (v - 256) * 2 * scale

    r = 14 * 2 * scale
    d.rectangle((p(236), p(262), p(276), p(284)), fill=BRICK)  # the link between the tiles
    for x in (70, 262):
        d.rounded_rectangle((p(x), p(150), p(x + 180), p(364)), radius=r, fill=BRICK)  # edge
        d.rounded_rectangle((p(x), p(150), p(x + 180), p(350)), radius=r, fill=CREAM)
    f = font(int(150 * 2 * scale))
    d.text((p(160), p(250)), "N", font=f, fill=INK, anchor="mm")
    d.text((p(352), p(250)), "T", font=f, fill=VERMILION, anchor="mm")
    d.rectangle((p(290), p(316), p(414), p(324)), fill=VERMILION)
    return img.resize((size, size), Image.LANCZOS)


draw(192, True, 1).save(os.path.join(OUT, "icon-192.png"))
draw(512, True, 1).save(os.path.join(OUT, "icon-512.png"))
draw(512, False, 0.7).save(os.path.join(OUT, "icon-maskable-512.png"))
# iOS applies its own mask; use a full-bleed square
draw(180, False, 0.85).save(os.path.join(OUT, "apple-touch-icon.png"))
