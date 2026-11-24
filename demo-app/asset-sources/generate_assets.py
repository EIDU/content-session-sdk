"""Draws the demo app's pictures and synthesises its sounds.

Everything the demo app bundles is made here, so there are no licences to track. Run it from the
repository root with Python 3, Pillow (with WebP support) and
soundfile (which bundles libsndfile, for Ogg Vorbis):

    python demo-app/asset-sources/generate_assets.py

Pictures are drawn at 4x and scaled down, then saved as WebP at the largest size the app shows
them on a 1080p tablet. Sounds are short mono 16 kHz Ogg Vorbis files. The script overwrites the files
in src/main/res and src/main/assets; commit the results together with any change to this script.
"""

import io
import math
import os
import random

import soundfile
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main")
RES = os.path.join(ROOT, "res")
PICTURES = os.path.join(ROOT, "assets", "lessons", "pictures")
SOUNDS = os.path.join(ROOT, "assets", "lessons", "sounds")

SS = 4  # supersampling factor

# Counting pictures are shown at up to 80 dp: 120 px on a 1080p tablet (about 1.5 px per dp).
PICTURE_SIZE = 120

OUTLINE = (74, 46, 24, 255)
GIRAFFE = (247, 197, 72, 255)
GIRAFFE_LIGHT = (252, 228, 168, 255)
SPOT = (201, 123, 46, 255)
HORN = (139, 90, 43, 255)
EYE_DARK = (45, 27, 14, 255)
WHITE = (255, 255, 255, 255)
CHEEK = (245, 140, 140, 150)


class Canvas:
    """A transparent canvas drawn at SS times its final size."""

    def __init__(self, width, height, background=(0, 0, 0, 0)):
        self.width, self.height = width, height
        self.image = Image.new("RGBA", (width * SS, height * SS), background)
        self.draw = ImageDraw.Draw(self.image)

    def _box(self, cx, cy, rx, ry):
        return [(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS]

    def ellipse(self, cx, cy, rx, ry, fill, outline=OUTLINE, width=5):
        self.draw.ellipse(
            self._box(cx, cy, rx, ry),
            fill=fill,
            outline=outline,
            width=int(width * SS) if outline else 0,
        )

    def polygon(self, points, fill, outline=OUTLINE, width=5):
        scaled = [(x * SS, y * SS) for x, y in points]
        self.draw.polygon(scaled, fill=fill)
        if outline:
            self.draw.line(scaled + [scaled[0]], fill=outline, width=int(width * SS), joint="curve")

    def line(self, points, fill, width):
        self.draw.line([(x * SS, y * SS) for x, y in points], fill=fill, width=int(width * SS), joint="curve")
        r = width / 2
        for x, y in (points[0], points[-1]):
            self.draw.ellipse(self._box(x, y, r, r), fill=fill)

    def arc(self, cx, cy, rx, ry, start, end, fill, width):
        self.draw.arc(self._box(cx, cy, rx, ry), start, end, fill=fill, width=int(width * SS))

    def overlay(self, other):
        self.image = Image.alpha_composite(self.image, other.image)
        self.draw = ImageDraw.Draw(self.image)

    def result(self, size=None):
        """Scales down to the final size, or to size x size pixels."""
        target = (size, size) if size else (self.width, self.height)
        return self.image.resize(target, Image.LANCZOS)


def save_webp(image, path, lossless=False, quality=82):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if lossless:
        image.save(path, "WEBP", lossless=True, quality=100, method=6)
    else:
        image.save(path, "WEBP", quality=quality, method=6)


def star_points(cx, cy, outer, inner, points=5, rotation=-90):
    result = []
    for i in range(points * 2):
        radius = outer if i % 2 == 0 else inner
        angle = math.radians(rotation + i * 180 / points)
        result.append((cx + radius * math.cos(angle), cy + radius * math.sin(angle)))
    return result


def cute_face(c, cx, cy, scale=1.0, happy=False):
    """Two shiny eyes and a smile, used on several objects."""
    dx = 11 * scale
    for side in (-1, 1):
        if happy:
            c.arc(cx + side * dx, cy + 2 * scale, 6 * scale, 5 * scale, 200, 340, EYE_DARK, 2.6 * scale)
        else:
            c.ellipse(cx + side * dx, cy, 4.6 * scale, 5.6 * scale, EYE_DARK, outline=None)
            c.ellipse(cx + side * dx + 1.6 * scale, cy - 2 * scale, 1.6 * scale, 1.6 * scale, WHITE, outline=None)
    c.arc(cx, cy + 6 * scale, 7 * scale, 5 * scale, 20, 160, EYE_DARK, 2.4 * scale)


# --- Twiga -------------------------------------------------------------------------------------


def draw_twiga(cheer=False):
    w, h = 300, 350
    c = Canvas(w, h)
    cx = 150

    # Neck with spots.
    c.polygon([(112, 350), (188, 350), (176, 205), (124, 205)], GIRAFFE, width=5)
    for x, y, rx, ry in [(140, 300, 14, 11), (166, 262, 11, 9), (133, 245, 9, 8), (163, 325, 12, 9)]:
        c.ellipse(x, y, rx, ry, SPOT, outline=None)

    # Horns (ossicones) and ears behind the head.
    c.line([(118, 82), (104, 34)], HORN, 12)
    c.line([(182, 82), (196, 34)], HORN, 12)
    c.ellipse(103, 31, 13, 13, HORN, width=4)
    c.ellipse(197, 31, 13, 13, HORN, width=4)
    c.polygon([(70, 112), (30, 92), (38, 128), (72, 130)], GIRAFFE, width=4.5)
    c.polygon([(230, 112), (270, 92), (262, 128), (228, 130)], GIRAFFE, width=4.5)
    c.ellipse(46, 112, 9, 6, (246, 176, 160, 255), outline=None)
    c.ellipse(254, 112, 9, 6, (246, 176, 160, 255), outline=None)

    # Head and muzzle.
    c.ellipse(cx, 140, 90, 78, GIRAFFE, width=5)
    for x, y, rx, ry in [(108, 98, 10, 8), (194, 94, 12, 9), (150, 82, 8, 6)]:
        c.ellipse(x, y, rx, ry, SPOT, outline=None)
    c.ellipse(cx, 182, 62, 40, GIRAFFE_LIGHT, width=4.5)
    c.ellipse(130, 172, 6, 4.5, HORN, outline=None)
    c.ellipse(170, 172, 6, 4.5, HORN, outline=None)

    # Eyes.
    if cheer:
        for x in (118, 182):
            c.arc(x, 136, 18, 15, 200, 340, EYE_DARK, 6)
    else:
        for x in (118, 182):
            c.ellipse(x, 128, 22, 25, WHITE, width=4)
            c.ellipse(x + 4, 133, 13, 14, EYE_DARK, outline=None)
            c.ellipse(x + 9, 126, 5, 5, WHITE, outline=None)
            c.ellipse(x - 1, 139, 2.5, 2.5, WHITE, outline=None)

    # Cheeks, on their own layer so they blend.
    cheeks = Canvas(w, h)
    cheeks.ellipse(86, 168, 15, 9, CHEEK, outline=None)
    cheeks.ellipse(214, 168, 15, 9, CHEEK, outline=None)
    c.overlay(cheeks)

    # Mouth.
    if cheer:
        c.draw.chord(c._box(cx, 190, 26, 22), 0, 180, fill=(140, 40, 40, 255), outline=OUTLINE, width=4 * SS)
        c.draw.chord(c._box(cx, 204, 14, 9), 180, 360, fill=(240, 110, 120, 255))
        for x, y, size in [(40, 40, 14), (262, 52, 11), (30, 200, 9), (270, 190, 12)]:
            c.polygon(star_points(x, y, size, size * 0.45), (255, 214, 64, 255), width=2.5)
    else:
        c.arc(cx, 186, 22, 16, 20, 160, OUTLINE, 5)

    return c.result()


# --- Counting pictures -------------------------------------------------------------------------


def draw_mango():
    c = Canvas(112, 112)
    c.ellipse(56, 62, 38, 40, (255, 176, 46, 255), width=4)
    shine = Canvas(112, 112)
    shine.ellipse(70, 50, 16, 22, (255, 214, 92, 170), outline=None)
    shine.ellipse(40, 80, 14, 10, (240, 110, 40, 120), outline=None)
    c.overlay(shine)
    c.line([(56, 24), (60, 14)], HORN, 5)
    c.polygon([(60, 18), (84, 8), (98, 18), (78, 26)], (88, 178, 72, 255), width=3.5)
    cute_face(c, 56, 64, 1.1)
    return c.result(PICTURE_SIZE)


def draw_fish():
    c = Canvas(112, 112)
    c.polygon([(80, 56), (106, 34), (102, 56), (106, 80)], (255, 140, 90, 255), width=4)
    c.ellipse(50, 56, 40, 28, (72, 170, 236, 255), width=4)
    c.polygon([(40, 30), (62, 22), (62, 34)], (255, 140, 90, 255), width=3)
    c.ellipse(52, 66, 18, 8, (160, 214, 250, 255), outline=None)
    c.ellipse(32, 50, 7, 8, WHITE, width=2.5)
    c.ellipse(30, 51, 4, 4.5, EYE_DARK, outline=None)
    c.arc(26, 62, 7, 5, 20, 150, EYE_DARK, 2.4)
    return c.result(PICTURE_SIZE)


def draw_star():
    c = Canvas(112, 112)
    c.polygon(star_points(56, 60, 50, 23), (255, 208, 48, 255), width=4.5)
    cute_face(c, 56, 62, 1.0)
    return c.result(PICTURE_SIZE)


def draw_banana():
    c = Canvas(112, 112)
    # A curved centre line, thickest in the middle and thin at both tips.
    outer, inner = [], []
    steps = 24
    for i in range(steps + 1):
        t = i / steps
        angle = math.radians(25 + 130 * t)
        thickness = 4 + 26 * math.sin(math.pi * t)
        dx, dy = math.cos(angle), math.sin(angle)
        outer.append((56 + (50 + thickness / 2) * dx, 20 + (50 + thickness / 2) * dy))
        inner.append((56 + (50 - thickness / 2) * dx, 20 + (50 - thickness / 2) * dy))
    c.polygon(outer + list(reversed(inner)), (255, 222, 70, 255), width=4)
    c.line([outer[0], (outer[0][0] + 6, outer[0][1] - 8)], HORN, 6)
    c.ellipse(outer[-1][0] + 1, outer[-1][1] - 1, 3.5, 3.5, HORN, outline=None)
    cute_face(c, 56, 60, 0.85)
    return c.result(PICTURE_SIZE)


def draw_ball():
    c = Canvas(112, 112)
    colours = [(240, 76, 76, 255), (255, 255, 255, 255), (255, 208, 48, 255),
               (255, 255, 255, 255), (64, 140, 230, 255), (255, 255, 255, 255)]
    for i, colour in enumerate(colours):
        c.draw.pieslice(c._box(56, 56, 46, 46), -90 + i * 60, -30 + i * 60, fill=colour)
    c.ellipse(56, 56, 46, 46, None, width=4.5)
    c.ellipse(56, 56, 9, 9, (255, 255, 255, 255), width=3)
    c.ellipse(38, 34, 9, 6, (255, 255, 255, 190), outline=None)
    return c.result(PICTURE_SIZE)


def draw_butterfly():
    c = Canvas(112, 112)
    for side in (-1, 1):
        c.ellipse(56 + side * 26, 38, 24, 26, (190, 120, 240, 255), width=4)
        c.ellipse(56 + side * 22, 76, 18, 20, (250, 130, 190, 255), width=4)
        c.ellipse(56 + side * 28, 36, 8, 8, (255, 230, 120, 255), outline=None)
    c.line([(52, 20), (44, 6)], OUTLINE, 3)
    c.line([(60, 20), (68, 6)], OUTLINE, 3)
    c.ellipse(56, 56, 8, 34, (110, 70, 50, 255), width=3)
    return c.result(PICTURE_SIZE)


# --- Background and launcher icon ---------------------------------------------------------------


def draw_background():
    w, h = 1280, 720
    image = Image.new("RGBA", (w, h))
    pixels = image.load()
    top, bottom = (150, 214, 255), (226, 244, 255)
    for y in range(h):
        t = y / h
        colour = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,)
        for x in range(w):
            pixels[x, y] = colour
    c = Canvas(w, h)
    c.image = image.resize((w * SS, h * SS))
    c.draw = ImageDraw.Draw(c.image)
    # Sun and clouds.
    c.ellipse(1120, 110, 70, 70, (255, 221, 87, 255), outline=None)
    for x, y in [(220, 120), (640, 80), (920, 190)]:
        for dx, dy, r in [(0, 0, 38), (40, -14, 46), (84, 0, 36), (42, 14, 40)]:
            c.ellipse(x + dx, y + dy, r * 1.2, r, (255, 255, 255, 235), outline=None)
    # Hills.
    c.ellipse(260, 820, 620, 260, (132, 204, 96, 255), outline=None)
    c.ellipse(1060, 860, 700, 280, (108, 186, 80, 255), outline=None)
    c.ellipse(640, 900, 900, 260, (154, 216, 110, 255), outline=None)
    # An acacia tree.
    c.line([(1010, 640), (1000, 520)], (120, 82, 50, 255), 18)
    c.line([(1003, 560), (960, 500)], (120, 82, 50, 255), 10)
    c.line([(1003, 560), (1050, 505)], (120, 82, 50, 255), 10)
    c.ellipse(1005, 490, 110, 34, (86, 160, 70, 255), outline=None)
    # Drawn on a 1280 x 720 grid, saved at 1920 x 1080: a 1080p tablet held sideways, the
    # largest screen the app is made for. On smaller screens Android scales it down.
    image = c.image.resize((1920, 1080), Image.LANCZOS).filter(ImageFilter.GaussianBlur(0.9))
    return image.convert("RGB")


def draw_launcher_icon(size):
    c = Canvas(192, 192)
    c.ellipse(96, 96, 92, 92, (255, 150, 60, 255), outline=None)
    twiga = draw_twiga().resize((150, 175), Image.LANCZOS)
    icon = c.result()
    icon.alpha_composite(twiga, (21, 14))
    return icon.resize((size, size), Image.LANCZOS)


# --- Sounds --------------------------------------------------------------------------------------

RATE = 16000


def write_ogg(path, samples):
    """Normalises the samples to 80% of full scale and saves them as mono Ogg Vorbis.

    libsndfile gives each Ogg stream a random serial number, so the bytes differ on every run. An
    existing file is only replaced when its audio changed, so rerunning the script leaves git clean.
    """
    os.makedirs(os.path.dirname(path), exist_ok=True)
    peak = max(1e-6, max(abs(s) for s in samples))
    encoded = io.BytesIO()
    encoded.name = "sound.ogg"
    soundfile.write(
        encoded,
        [0.8 * s / peak for s in samples],
        RATE,
        format="OGG",
        subtype="VORBIS",
        compression_level=0.6,
    )
    if os.path.exists(path):
        encoded.seek(0)
        if soundfile.read(path)[0].tolist() == soundfile.read(encoded)[0].tolist():
            return
    with open(path, "wb") as out:
        out.write(encoded.getvalue())


def tone(freq, seconds, decay, harmonics=((1, 1.0), (2, 0.3), (3, 0.1))):
    n = int(RATE * seconds)
    attack = int(RATE * 0.005)
    out = []
    for i in range(n):
        t = i / RATE
        env = math.exp(-decay * t) * min(1.0, i / max(1, attack))
        out.append(env * sum(a * math.sin(2 * math.pi * freq * k * t) for k, a in harmonics))
    return out


def mix(*parts):
    """Each part is (start_seconds, samples)."""
    length = max(int(start * RATE) + len(s) for start, s in parts)
    out = [0.0] * length
    for start, s in parts:
        offset = int(start * RATE)
        for i, v in enumerate(s):
            out[offset + i] += v
    return out


def make_sounds():
    write_ogg(os.path.join(SOUNDS, "tap.ogg"), tone(880, 0.06, 60))
    write_ogg(os.path.join(SOUNDS, "right.ogg"), mix((0, tone(1047, 0.3, 9)), (0.09, tone(1319, 0.3, 9))))
    buzz = tone(196, 0.3, 8, harmonics=((1, 1.0), (1.03, 0.8), (2, 0.2)))
    write_ogg(os.path.join(SOUNDS, "wrong.ogg"), buzz)
    notes = [523, 659, 784, 1047]
    write_ogg(
        os.path.join(SOUNDS, "cheer.ogg"),
        mix(*[(i * 0.08, tone(f, 0.24 if i < 3 else 0.2, 8)) for i, f in enumerate(notes)]),
    )


def main():
    random.seed(7)
    nodpi = os.path.join(RES, "drawable-nodpi")
    save_webp(draw_twiga(), os.path.join(nodpi, "twiga_happy.webp"), quality=88)
    save_webp(draw_twiga(cheer=True), os.path.join(nodpi, "twiga_cheer.webp"), quality=88)
    save_webp(draw_background(), os.path.join(nodpi, "background.webp"), quality=70)

    for name, draw in [
        ("mango", draw_mango),
        ("fish", draw_fish),
        ("star", draw_star),
        ("banana", draw_banana),
        ("ball", draw_ball),
        ("butterfly", draw_butterfly),
    ]:
        save_webp(draw(), os.path.join(PICTURES, name + ".webp"), quality=88)

    for folder, size in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        path = os.path.join(RES, "mipmap-" + folder, "ic_launcher.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        draw_launcher_icon(size).save(path, optimize=True)

    make_sounds()


if __name__ == "__main__":
    main()
