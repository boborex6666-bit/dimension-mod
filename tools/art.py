#!/usr/bin/env python3
"""Paints every texture. Run from the repo root."""
import json, math, os, random
from PIL import Image, ImageDraw

ROOT = 'src/main/resources/assets/sandmaw/textures'

def shade(c, d): return tuple(max(0, min(255, v + d)) for v in c)
def save(img, path):
    p = f'{ROOT}/{path}.png'; os.makedirs(os.path.dirname(p), exist_ok=True); img.save(p)

def noise(w, h, base, amp=12, seed=0):
    r = random.Random(seed); img = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h): img.putpixel((x, y), shade(base, r.randint(-amp, amp)) + (255,))
    return img

# ---- worm hides: regions match WormModel.java ----
SKINS = {
    'dune': ((188, 142, 88), (226, 190, 128), (110, 72, 44)),
    'ember': ((150, 62, 40), (218, 112, 52), (74, 26, 22)),
    'slate': ((104, 108, 116), (158, 164, 170), (52, 54, 64)),
    'grandfather': ((76, 62, 74), (178, 150, 100), (32, 22, 34)),
}

def hide(w, h, pal, seed):
    base, light, dark = pal
    img = noise(w, h, base, 10, seed); d = ImageDraw.Draw(img); r = random.Random(seed + 1)
    for y in range(0, h, 6):
        d.line([(0, y), (w, y)], fill=dark + (255,))
        d.line([(0, y + 1), (w, y + 1)], fill=light + (255,))
        for x in range((y // 6) % 2 * 5, w, 10):
            d.line([(x, y + 2), (x, y + 5)], fill=shade(base, -28) + (255,))
    for _ in range(w * h // 60):
        x, y = r.randrange(w), r.randrange(h); d.point((x, y), fill=r.choice([light, dark]) + (255,))
    return img

def worm(name, pal, dead):
    base, light, dark = pal
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    img.paste(hide(120, 60, pal, 5), (0, 0))
    img.paste(hide(112, 56, pal, 9), (0, 64))
    bone = (226, 214, 178) if name != 'grandfather' else (246, 214, 120)
    img.paste(noise(28, 12, bone, 8, 2), (124, 0))
    img.paste(noise(28, 14, shade(bone, -30), 8, 3), (124, 14))
    for box, pos, seed in (((68, 24), (152, 0), 11), ((48, 34), (152, 28), 12)):
        img.paste(hide(box[0], box[1], (shade(base, -18), base, dark), seed), pos)
    img.paste(noise(34, 12, dark, 12, 4), (112, 64))
    throat = noise(58, 29, (86, 22, 30), 8, 6); d = ImageDraw.Draw(throat)
    # front face of the throat box starts at u=1, v=1
    for i, c in enumerate([(120, 30, 40), (86, 20, 30), (52, 10, 20), (18, 2, 8)]):
        d.ellipse([1 + i * 3, 1 + i * 3, 28 - i * 3, 28 - i * 3], fill=c + (255,))
    for i in range(16):
        a = i * math.pi / 8; d.point((14 + round(11 * math.cos(a)), 14 + round(11 * math.sin(a))), fill=bone + (255,))
    img.paste(throat, (0, 176))
    leather = noise(76, 17, (112, 60, 30), 8, 8); d = ImageDraw.Draw(leather)
    for x in range(2, 76, 9): d.rectangle([x, 2, x + 2, 14], fill=(188, 192, 198, 255))
    img.paste(leather, (0, 208))
    if dead:
        g = img.convert('LA').convert('RGBA')
        img = Image.blend(img, g, 0.6); img.putalpha(g.getchannel('A'))
    save(img, f'entity/{name}' + ('_dead' if dead else ''))

for n, p in SKINS.items():
    worm(n, p, False); worm(n, p, True)

# ---- blocks ----
def sand(name, base, seed):
    img = noise(16, 16, base, 9, seed); d = ImageDraw.Draw(img)
    for y in (3, 8, 13):
        for x in range(16): d.point((x, y + round(math.sin(x * math.pi / 8 + y))), fill=shade(base, -18) + (255,))
    save(img, f'block/{name}')

sand('dune_sand', (222, 184, 112), 1); sand('ember_sand', (184, 90, 48), 2); sand('bone_sand', (198, 188, 164), 3)

def bricks(name, base, mortar, seed, glyph=None):
    img = noise(16, 16, base, 8, seed); d = ImageDraw.Draw(img)
    for y in (0, 8): d.line([(0, y), (15, y)], fill=mortar + (255,))
    d.line([(0, 0), (0, 8)], fill=mortar + (255,)); d.line([(8, 8), (8, 15)], fill=mortar + (255,))
    if glyph:
        d.ellipse([3, 3, 12, 12], outline=glyph + (255,)); d.ellipse([6, 6, 9, 9], outline=glyph + (255,))
        for p in ((7, 2), (7, 13), (2, 7), (13, 7)): d.point(p, fill=glyph + (255,))
    save(img, f'block/{name}')

bricks('dune_stone', (184, 146, 96), (140, 106, 70), 4)
bricks('temple_brick', (128, 92, 68), (70, 48, 40), 5)
bricks('temple_glyph', (108, 76, 60), (60, 40, 34), 6, (70, 220, 240))

img = noise(16, 16, (240, 190, 90), 20, 7); d = ImageDraw.Draw(img)
d.rectangle([0, 0, 15, 15], outline=(96, 66, 44, 255)); d.rectangle([5, 5, 10, 10], fill=(255, 240, 180, 255))
save(img, 'block/temple_lamp')
img = noise(16, 16, (50, 34, 46), 7, 8); d = ImageDraw.Draw(img)
d.polygon([(8, 1), (14, 8), (8, 14), (1, 8)], outline=(214, 170, 80, 255))
d.ellipse([5, 5, 11, 11], fill=(60, 210, 245, 255)); d.ellipse([7, 6, 8, 7], fill=(220, 255, 255, 255))
save(img, 'block/rift_altar')
img = noise(16, 16, (176, 128, 84), 10, 9); d = ImageDraw.Draw(img)
for i in range(0, 32, 5): d.line([(i, 0), (i - 16, 16)], fill=(120, 80, 52, 255))
d.rectangle([0, 0, 15, 15], outline=(90, 60, 40, 255))
save(img, 'block/worm_tarp')
img = noise(16, 16, (150, 110, 66), 10, 10); d = ImageDraw.Draw(img)
for y in range(1, 16, 4):
    for x in range(0, 16, 4): d.line([(x, y), (x + 2, y + 2), (x + 4, y)], fill=(96, 68, 40, 255))
save(img, 'block/palm_log')
r = random.Random(11); img = noise(16, 16, (66, 142, 60), 22, 11)
for _ in range(46): img.putpixel((r.randrange(16), r.randrange(16)), (0, 0, 0, 0))
save(img, 'block/palm_leaves')
img = noise(16, 16, (226, 216, 186), 9, 12); d = ImageDraw.Draw(img)
for x in (3, 9, 13): d.line([(x, 0), (x - 1, 15)], fill=(178, 164, 132, 255))
save(img, 'block/worm_bone')

def water(name, size, frames):
    img = Image.new('RGBA', (size, size * frames))
    for f in range(frames):
        for x in range(size):
            for y in range(size):
                p = 2 * math.pi / size; t = 2 * math.pi * f / frames
                v = math.sin(x * p + t) + math.sin(y * p * 2 - t) + math.sin((x + y) * p + t)
                img.putpixel((x, y + f * size), shade((30, 150, 240), int(v * 22)) + (235,))
    save(img, f'block/{name}')
    json.dump({'animation': {'frametime': 3}}, open(f'{ROOT}/block/{name}.png.mcmeta', 'w'))

water('nectar_still', 16, 16); water('nectar_flow', 32, 16)

# ---- items ----
OUT = (40, 24, 20, 255)
def item(name, draw):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); draw(ImageDraw.Draw(img))
    edge = img.copy()
    for x in range(16):
        for y in range(16):
            if img.getpixel((x, y))[3] == 0 and any(0 <= x + a < 16 and 0 <= y + b < 16 and img.getpixel((x + a, y + b))[3]
                                                    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                edge.putpixel((x, y), OUT)
    save(edge, f'item/{name}')

BONE, GOLD, IRON, WOOD, BLUE = (232, 220, 186), (240, 196, 80), (196, 200, 208), (124, 84, 48), (50, 170, 245)

def sword(blade, edge, grip):
    def f(d):
        d.line([(5, 9), (13, 1)], fill=blade, width=2); d.line([(7, 9), (14, 2)], fill=edge)
        d.line([(3, 7), (8, 12)], fill=grip, width=2); d.line([(1, 14), (4, 11)], fill=WOOD, width=2)
    return f
def spear(tip, edge, band):
    def f(d):
        d.line([(1, 14), (10, 5)], fill=WOOD); d.polygon([(9, 4), (14, 1), (11, 6)], fill=tip)
        d.line([(11, 4), (13, 2)], fill=edge); d.line([(8, 6), (9, 7)], fill=band, width=2)
    return f

item('tooth_sword', sword(BONE, (255, 250, 230), (170, 96, 50)))
item('grandfather_blade', sword(GOLD, (120, 240, 255), (130, 60, 160)))
item('tooth_spear', spear(BONE, (255, 250, 230), (170, 60, 40)))
item('grandfather_spear', spear(GOLD, (120, 240, 255), (130, 60, 160)))
item('worm_tooth', lambda d: d.polygon([(3, 3), (10, 3), (12, 7), (13, 13), (8, 9), (4, 7)], fill=BONE))
item('grandfather_tooth', lambda d: (d.polygon([(2, 2), (11, 2), (13, 7), (13, 14), (7, 10), (3, 7)], fill=GOLD),
                                     d.line([(5, 4), (11, 10)], fill=(255, 240, 180))))
item('worm_skin', lambda d: (d.polygon([(2, 4), (7, 2), (13, 3), (14, 9), (10, 13), (3, 12)], fill=(188, 142, 88)),
                             [d.line([(3, y), (12, y - 1)], fill=(120, 80, 50)) for y in (6, 9, 12)]))
item('worm_bait', lambda d: (d.ellipse([3, 4, 12, 12], fill=(160, 90, 60)), d.ellipse([5, 5, 8, 8], fill=(100, 160, 60)),
                             d.point([(10, 7), (8, 10), (11, 9)], fill=GOLD)))
item('worm_harness', lambda d: (d.arc([2, 2, 13, 13], 180, 360, fill=(140, 74, 36), width=3),
                                d.rectangle([2, 8, 4, 13], fill=(140, 74, 36)), d.rectangle([11, 8, 13, 13], fill=(140, 74, 36)),
                                d.rectangle([6, 2, 9, 5], fill=IRON)))
def thumper(metal, head):
    def f(d):
        d.rectangle([5, 1, 10, 3], fill=head); d.line([(7, 4), (7, 9)], fill=metal, width=2)
        d.rectangle([4, 9, 11, 12], fill=metal); d.line([(4, 12), (2, 14)], fill=metal); d.line([(11, 12), (13, 14)], fill=metal)
        d.rectangle([6, 10, 9, 11], fill=BLUE)
    return f
item('thumper', thumper(IRON, (140, 144, 152)))
item('netherite_thumper', thumper((76, 66, 74), GOLD))
item('dune_heart', lambda d: (d.polygon([(8, 14), (2, 7), (3, 3), (6, 2), (8, 5), (10, 2), (13, 3), (14, 7)], fill=GOLD),
                              d.ellipse([5, 5, 10, 10], fill=BLUE), d.point([(6, 6), (7, 6)], fill=(230, 255, 255))))
item('tremor_compass', lambda d: (d.ellipse([1, 1, 14, 14], fill=(188, 150, 90)), d.ellipse([3, 3, 12, 12], fill=(60, 40, 40)),
                                  d.line([(7, 7), (11, 4)], fill=(230, 60, 40), width=2), d.line([(7, 8), (4, 11)], fill=BONE)))
def bucket(d):
    d.polygon([(3, 6), (12, 6), (11, 14), (4, 14)], fill=IRON); d.ellipse([3, 4, 12, 8], fill=BLUE)
    d.arc([3, 0, 12, 10], 180, 360, fill=(130, 134, 142))
item('nectar_bucket', bucket)
for n in ('dune', 'ember', 'slate'):
    base, light, dark = SKINS[n]
    def pail(d, base=base, light=light, dark=dark):
        d.polygon([(3, 8), (12, 8), (11, 14), (4, 14)], fill=IRON)
        d.ellipse([4, 2, 11, 10], fill=base); d.ellipse([6, 3, 9, 6], fill=dark)
        d.point([(6, 3), (9, 3), (6, 6), (9, 6)], fill=BONE); d.line([(5, 8), (10, 8)], fill=light)
    item(f'{n}_wormling_pail', pail)
