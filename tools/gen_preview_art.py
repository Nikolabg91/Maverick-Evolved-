#!/usr/bin/env python3
"""Invented pictures for the screenshot tests (Paparazzi can't load posters from the internet)."""
import math, random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

OUT = Path(__file__).resolve().parent.parent / "app/src/test/resources/art"
W, H = 960, 540

def grad(stops):
    im = Image.new("RGB", (1, 64))
    for y in range(64):
        t = y / 63
        for (a, c1), (b, c2) in zip(stops, stops[1:]):
            if a <= t <= b:
                k = (t - a) / (b - a or 1)
                im.putpixel((0, y), tuple(int(c1[i] + (c2[i] - c1[i]) * k) for i in range(3)))
                break
    return im.resize((W, H), Image.BICUBIC)

def glow(im, x, y, r, c, a=255):
    l = Image.new("RGB", (W, H)); d = ImageDraw.Draw(l)
    d.ellipse((x - r, y - r, x + r, y + r), fill=tuple(int(v * a / 255) for v in c))
    return ImageChops.screen(im, l.filter(ImageFilter.GaussianBlur(r * 0.55)))

def ridge(rnd, base, amp, rough=0.55):
    pts = [0.0, 0.0]; s = 1.0
    while len(pts) < 500:
        n = []
        for a, b in zip(pts, pts[1:]): n += [a, (a + b) / 2 + rnd.uniform(-s, s)]
        pts = n + [pts[-1]]; s *= rough
    return [(i * W / (len(pts) - 1), base + p * amp) for i, p in enumerate(pts)]

def layer(im, pts, c, soft=0):
    m = Image.new("L", (W, H)); ImageDraw.Draw(m).polygon(pts + [(W, H), (0, H)], fill=255)
    if soft: m = m.filter(ImageFilter.GaussianBlur(soft))
    im.paste(Image.new("RGB", (W, H), c), mask=m)

def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def stars(im, rnd, n, top=0.7):
    d = ImageDraw.Draw(im)
    for _ in range(n):
        x, y, v = rnd.randrange(W), rnd.randrange(int(H * top)), rnd.randrange(90, 255)
        d.ellipse((x, y, x + (v > 225), y + (v > 225)), fill=(v, v, v))

def person(im, x, y, h, c):
    d = ImageDraw.Draw(im); w = h * 0.30
    d.ellipse((x - h * .085, y - h, x + h * .085, y - h * .82), fill=c)
    d.rounded_rectangle((x - w / 2, y - h * .8, x + w / 2, y - h * .40), h * .08, fill=c)
    d.polygon([(x - w * .45, y - h * .45), (x - w * .05, y - h * .45), (x - w * .12, y), (x - w * .5, y)], fill=c)
    d.polygon([(x + w * .05, y - h * .45), (x + w * .45, y - h * .45), (x + w * .5, y), (x + w * .12, y)], fill=c)

def finish(im):
    v = Image.new("L", (W, H), 0); ImageDraw.Draw(v).ellipse((-W * .25, -H * .35, W * 1.25, H * 1.35), fill=255)
    v = v.filter(ImageFilter.GaussianBlur(90))
    im = Image.composite(im, Image.eval(im, lambda p: int(p * .45)), v)
    n = Image.effect_noise((W, H), 16).convert("RGB")
    return ImageChops.overlay(im, Image.blend(Image.new("RGB", (W, H), (128,) * 3), n, .35))

def planet(rnd, sky, body, ring, ground, who=True):
    im = grad(sky); stars(im, rnd, 260)
    px, py, r = W * .78, H * .26, 165
    im = glow(im, px, py, r * 1.35, body, 120)
    p = Image.new("RGB", (W, H)); d = ImageDraw.Draw(p); d.ellipse((px - r, py - r, px + r, py + r), fill=body)
    for i in range(14):
        yy = py - r + i * r / 7; d.rectangle((px - r, yy, px + r, yy + rnd.randrange(4, 16)), fill=mix(body, (30, 18, 10), rnd.uniform(.05, .35)))
    m = Image.new("L", (W, H)); ImageDraw.Draw(m).ellipse((px - r, py - r, px + r, py + r), fill=255)
    sh = Image.new("L", (W, H)); ImageDraw.Draw(sh).ellipse((px - r * 1.5, py - r * 1.3, px + r * .75, py + r * .95), fill=255); sh = sh.filter(ImageFilter.GaussianBlur(40))
    im.paste(p.filter(ImageFilter.GaussianBlur(3)), mask=ImageChops.multiply(m, Image.eval(sh, lambda v: 45 + v * 210 // 255)))
    if ring:
        l = Image.new("L", (W, H)); d = ImageDraw.Draw(l)
        for k in range(26): d.ellipse((px - r * (1.35 + k * .025), py - r * (.22 + k * .006), px + r * (1.35 + k * .025), py + r * (.22 + k * .006)), outline=rnd.randrange(50, 200), width=2)
        l = l.rotate(18, center=(px, py)); im.paste(Image.new("RGB", (W, H), mix(body, (255, 240, 210), .6)), mask=l)
    im = glow(im, W * .55, H * .72, 150, (255, 170, 80), 130)
    for i in range(4): layer(im, ridge(rnd, H * (.62 + i * .09), 70 - i * 8), mix(sky[-1][1], ground, (i + 1) / 4), 1)
    if who: person(im, W * .57, H * .97, 215, (10, 8, 7))
    return im

def mountains(rnd, sky, sun, dark, trees=False):
    im = grad(sky); im = glow(im, W * .66, H * .42, 120, sun, 235)
    for i in range(6): layer(im, ridge(rnd, H * (.46 + i * .10), 110 - i * 13), mix(sky[-1][1], dark, (i + 1) / 6), .8)
    if trees:
        d = ImageDraw.Draw(im)
        for _ in range(90):
            x, h = rnd.randrange(W), rnd.randrange(50, 150); y = H + 12
            for k in range(5): d.polygon([(x, y - h + k * h * .16), (x - h * (.07 + .035 * k), y - h * .72 + k * h * .18), (x + h * (.07 + .035 * k), y - h * .72 + k * h * .18)], fill=mix(dark, (0, 0, 0), .55))
    return im

def city(rnd, sky, lit, dark, who=0):
    im = grad(sky); im = glow(im, W * .6, H * .62, 220, lit, 150)
    for k in range(3):
        c = mix(sky[-1][1], dark, (k + 1) / 3); x = -10; d = ImageDraw.Draw(im)
        while x < W:
            w = rnd.randrange(36, 92); t = H * (.24 + k * .16) + rnd.randrange(0, 150)
            d.rectangle((x, t, x + w, H), fill=c)
            for yy in range(int(t) + 10, H, 14):
                for xx in range(x + 6, x + w - 6, 11):
                    if rnd.random() < .16 + .08 * k: d.rectangle((xx, yy, xx + 4, yy + 6), fill=mix(c, lit, rnd.uniform(.4, 1)))
            x += w + rnd.randrange(0, 10)
        im = im.filter(ImageFilter.GaussianBlur(2.2 - k))
    for i in range(who): person(im, W * (.5 + i * .13), H * 1.02, 260 - abs(i - 1) * 28, (8, 8, 11))
    return im

def corridor(rnd, c, lit):
    im = Image.new("RGB", (W, H), mix(c, (0, 0, 0), .75)); d = ImageDraw.Draw(im); cx, cy = W * .6, H * .46
    for i in range(26, 0, -1):
        k = (i / 26) ** 2.1; w, h = 60 + W * .75 * k, 45 + H * .8 * k
        d.rectangle((cx - w, cy - h, cx + w, cy + h), fill=mix(lit, mix(c, (0, 0, 0), .55 + .2 * (i % 2)), min(1, .25 + k * 1.6)))
        d.rectangle((cx - w * .2, cy - h + 1, cx + w * .2, cy - h + 3 + 12 * k), fill=mix(lit, (255, 255, 255), .5))
    im = glow(im.filter(ImageFilter.GaussianBlur(1.6)), cx, cy, 90, lit, 230); person(im, cx, H * .86, 250, (6, 8, 9)); return im

def stadium(rnd, grass, light):
    im = grad([(0, (8, 12, 22)), (.45, (26, 38, 60)), (1, (10, 14, 20))]); d = ImageDraw.Draw(im)
    for _ in range(5200):
        y = rnd.uniform(H * .20, H * .56); d.point((rnd.randrange(W), y), fill=mix((40, 50, 70), (230, 220, 200), rnd.random() ** 2))
    im = im.filter(ImageFilter.GaussianBlur(1)); d = ImageDraw.Draw(im)
    d.polygon([(0, H * .66), (W, H * .56), (W, H), (0, H)], fill=grass)
    for i in range(0, 12, 2): d.polygon([(i * 110 - 120, H), (i * 110 - 10, H), (i * 92 + 60, H * .6), (i * 92 - 20, H * .61)], fill=mix(grass, (255, 255, 255), .07))
    d.ellipse((W * .36, H * .70, W * .80, H * .93), outline=(220, 230, 220), width=3); d.line((W * .55, H * .6, W * .62, H), fill=(220, 230, 220), width=3)
    for x in (.12, .38, .66, .93): im = glow(im, W * x, H * .10, 55, light, 255)
    for x, h in ((.48, 150), (.63, 175), (.74, 130)): person(im, W * x, H * .9, h, (150, 30, 30) if x != .63 else (235, 235, 240))
    return im

def studio(rnd, a, b):
    im = grad([(0, a), (1, mix(a, (0, 0, 0), .6))])
    for i in range(9): im = glow(im, rnd.randrange(W), rnd.randrange(int(H * .7)), rnd.randrange(40, 130), mix(a, b, rnd.random()), 110)
    d = ImageDraw.Draw(im)
    for i in range(7): d.line((i * 170 - 60, 0, i * 170 + 120, H * .7), fill=mix(b, (255, 255, 255), .25), width=2)
    im = im.filter(ImageFilter.GaussianBlur(3)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((W * .32, H * .72, W * .98, H * 1.1), 30, fill=mix(b, (10, 10, 14), .55)); d.line((W * .33, H * .73, W * .97, H * .73), fill=mix(b, (255, 255, 255), .6), width=4)
    for x in (.52, .76): person(im, W * x, H * 1.22, 330, mix(a, (6, 6, 10), .8))
    d.rounded_rectangle((W * .32, H * .80, W * .98, H * 1.1), 30, fill=mix(b, (10, 10, 14), .62)); return im

def sea(rnd, sky, c, sun):
    im = grad(sky); im = glow(im, W * .68, H * .48, 95, sun, 255); d = ImageDraw.Draw(im); d.rectangle((0, H * .56, W, H), fill=c)
    for _ in range(900):
        y = rnd.uniform(H * .56, H); k = (y / H - .56) / .44; x = W * .68 + rnd.gauss(0, 50 + 300 * k); w = 6 + 60 * k
        d.line((x, y, x + w, y), fill=mix(c, sun, rnd.uniform(.1, .8) * (1 - k * .6)), width=1 + int(2 * k))
    x, y = W * .52, H * .62; d.polygon([(x - 60, y), (x + 70, y), (x + 48, y + 24), (x - 44, y + 24)], fill=(14, 12, 14)); d.polygon([(x, y - 4), (x, y - 120), (x + 55, y - 14)], fill=(28, 24, 26)); return im

N = (14, 11, 10)
ART = {
    "horizont": lambda r: planet(r, [(0, (20, 12, 22)), (.45, (94, 50, 40)), (1, (224, 138, 70))], (226, 168, 104), True, N),
    "mars": lambda r: planet(r, [(0, (16, 10, 24)), (.5, (110, 40, 34)), (1, (230, 120, 70))], (150, 170, 200), False, (40, 14, 10)),
    "dina": lambda r: planet(r, [(0, (5, 16, 24)), (.5, (16, 66, 80)), (1, (70, 150, 150))], (110, 160, 170), False, (4, 14, 18)),
    "kozmos": lambda r: planet(r, [(0, (6, 6, 18)), (.5, (44, 24, 70)), (1, (150, 60, 96))], (90, 110, 200), True, (10, 6, 18), False),
    "pad": lambda r: corridor(r, (40, 62, 68), (170, 215, 215)),
    "signal": lambda r: corridor(r, (84, 34, 24), (255, 170, 90)),
    "koreni": lambda r: mountains(r, [(0, (110, 130, 140)), (.6, (190, 170, 130)), (1, (196, 150, 90))], (255, 226, 170), (40, 32, 18), True),
    "severna": lambda r: mountains(r, [(0, (18, 30, 60)), (.6, (90, 110, 160)), (1, (200, 170, 180))], (255, 220, 200), (10, 18, 34), True),
    "vrh": lambda r: mountains(r, [(0, (36, 60, 96)), (.6, (150, 180, 200)), (1, (236, 214, 190))], (255, 244, 220), (24, 40, 50)),
    "divljina": lambda r: mountains(r, [(0, (60, 30, 20)), (.6, (206, 110, 50)), (1, (250, 190, 100))], (255, 230, 160), (30, 14, 8)),
    "inspektor": lambda r: city(r, [(0, (10, 14, 22)), (.6, (34, 48, 62)), (1, (70, 84, 92))], (240, 200, 130), (10, 12, 16), 3),
    "mreza": lambda r: city(r, [(0, (14, 8, 40)), (.6, (90, 24, 110)), (1, (230, 60, 130))], (90, 230, 255), (12, 6, 30), 1),
    "nocna": lambda r: city(r, [(0, (6, 10, 26)), (.6, (30, 40, 84)), (1, (190, 110, 80))], (255, 190, 110), (8, 8, 16), 0),
    "zora": lambda r: city(r, [(0, (50, 70, 110)), (.6, (200, 140, 120)), (1, (255, 200, 140))], (255, 230, 180), (30, 22, 34), 2),
    "tisina": lambda r: sea(r, [(0, (70, 90, 104)), (.6, (150, 166, 170)), (1, (190, 196, 190))], (44, 62, 72), (236, 232, 214)),
    "obala": lambda r: sea(r, [(0, (40, 24, 54)), (.6, (210, 96, 70)), (1, (255, 190, 110))], (52, 30, 52), (255, 196, 120)),
    "derbi": lambda r: stadium(r, (34, 92, 44), (235, 244, 255)),
    "tenis": lambda r: stadium(r, (150, 74, 40), (255, 240, 220)),
    "dnevnik": lambda r: studio(r, (14, 36, 84), (90, 170, 255)),
    "kviz": lambda r: studio(r, (70, 18, 80), (255, 150, 60)),
    "kuhinja": lambda r: studio(r, (90, 50, 22), (255, 210, 140)),
    "muzika": lambda r: studio(r, (20, 60, 60), (120, 255, 210)),
}
OUT.mkdir(parents=True, exist_ok=True)
for name, f in ART.items():
    rnd = random.Random(name)
    finish(f(rnd)).save(OUT / f"{name}.jpg", quality=86)
