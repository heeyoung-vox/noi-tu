"""Generate PNG icons with Pillow (dev-time only): python scripts/make-icons.py"""
from PIL import Image, ImageDraw, ImageFont
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "public")
PURPLE = (170, 59, 255, 255)
WHITE = (255, 255, 255, 255)
SOFT = (255, 255, 255, 217)


def font(px):
    for name in ("arialbd.ttf", "Arial Bold.ttf", "DejaVuSans-Bold.ttf"):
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
        d.rounded_rectangle((0, 0, s - 1, s - 1), radius=int(s * 112 / 512), fill=PURPLE)
    else:
        d.rectangle((0, 0, s, s), fill=PURPLE)
    c = s / 2

    def p(v):  # 512-space -> pixels, scaled about centre
        return c + (v - 256) * 2 * scale

    f = font(int(210 * 2 * scale))
    d.text((p(256), p(272)), "NT", font=f, fill=WHITE, anchor="mm")
    r = 14 * 2 * scale
    for cx in (150, 362):
        d.ellipse((p(cx) - r, p(400) - r, p(cx) + r, p(400) + r), fill=SOFT)
    d.rectangle((p(164), p(396), p(348), p(404)), fill=SOFT)
    return img.resize((size, size), Image.LANCZOS)


draw(192, True, 1).save(os.path.join(OUT, "icon-192.png"))
draw(512, True, 1).save(os.path.join(OUT, "icon-512.png"))
draw(512, False, 0.7).save(os.path.join(OUT, "icon-maskable-512.png"))
# iOS applies its own mask; use a full-bleed square
draw(180, False, 0.85).save(os.path.join(OUT, "apple-touch-icon.png"))
