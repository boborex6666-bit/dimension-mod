#!/usr/bin/env python3
"""Paints every texture. Run from the repo root."""
import json, math, os, random
from PIL import Image

ROOT = 'src/main/resources/assets/sandmaw/textures'
CLEAR = (0, 0, 0, 0)

def rgba(c, a=255): return (c[0], c[1], c[2], a)
def save(img, path):
    p = f'{ROOT}/{path}.png'; os.makedirs(os.path.dirname(p), exist_ok=True); img.save(p)
def pick(ramp, v, a=255):
    return rgba(ramp[max(0, min(len(ramp) - 1, int(v * len(ramp))))], a)

def hsh(x, y, s):
    h = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 65535

def vnoise(x, y, s, period=None):
    x0, y0 = math.floor(x), math.floor(y); fx, fy = x - x0, y - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    def g(i, j): return hsh(i % period, j % period, s) if period else hsh(i, j, s)
    a = g(x0, y0) * (1 - fx) + g(x0 + 1, y0) * fx; b = g(x0, y0 + 1) * (1 - fx) + g(x0 + 1, y0 + 1) * fx
    return a * (1 - fy) + b * fy

def cells(x, y, size, s, period=None):
    """Voronoi: (distance to nearest, gap to second, cell id, offset from its centre)."""
    gx, gy = int(x // size), int(y // size); best = []
    for i in range(gx - 1, gx + 2):
        for j in range(gy - 1, gy + 2):
            ki, kj = (i % period, j % period) if period else (i, j)
            px, py = (i + 0.15 + 0.7 * hsh(ki, kj, s)) * size, (j + 0.15 + 0.7 * hsh(ki, kj, s + 1)) * size
            best.append((math.hypot(x - px, y - py), hsh(ki, kj, s + 2), x - px, y - py))
    best.sort()
    return best[0][0], best[1][0] - best[0][0], best[0][1], (best[0][2], best[0][3])

# ------------------------------------------------------------------ worms
FLESH = [(30, 2, 10), (66, 8, 22), (112, 22, 36), (158, 40, 50), (196, 72, 70), (226, 122, 108)]
SKINS = {
    'dune': dict(hide=[(62, 36, 24), (104, 66, 40), (146, 98, 58), (184, 136, 82), (214, 170, 108), (238, 206, 146)],
                 bone=[(150, 128, 92), (192, 172, 128), (226, 212, 170), (250, 242, 212)], glow=None),
    'ember': dict(hide=[(40, 10, 10), (80, 22, 18), (122, 36, 24), (166, 58, 30), (204, 92, 38), (236, 138, 60)],
                  bone=[(140, 112, 90), (188, 164, 132), (224, 204, 168), (250, 236, 206)], glow=(255, 196, 64)),
    'slate': dict(hide=[(26, 30, 40), (48, 56, 70), (74, 86, 102), (104, 118, 132), (140, 154, 164), (184, 196, 200)],
                  bone=[(130, 130, 124), (176, 176, 166), (214, 214, 200), (244, 244, 232)], glow=None),
    'grandfather': dict(hide=[(16, 8, 20), (36, 20, 38), (58, 36, 56), (84, 60, 72), (118, 92, 88), (166, 138, 108)],
                        bone=[(150, 110, 40), (204, 160, 62), (240, 204, 100), (255, 236, 166)], glow=(110, 232, 255)),
}
S = 2  # texture pixels per model pixel

def faces(u, v, w, h, d):
    r = lambda x, y, a, b: (x * S, y * S, a * S, b * S)
    return {'top': r(u + d, v, w, d), 'bottom': r(u + d + w, v, w, d), 'west': r(u, v + d, d, h),
            'front': r(u + d, v + d, w, h), 'east': r(u + d + w, v + d, d, h), 'back': r(u + 2 * d + w, v + d, w, h)}

def paint(img, rect, fn):
    x0, y0, w, h = rect
    for x in range(w):
        for y in range(h): img.putpixel((x0 + x, y0 + y), fn(x, y, w, h))

def hide(skin, seed, level=0.52, grad=0.22, size=11):
    ramp, glow = skin['hide'], skin['glow']
    def fn(x, y, w, h):
        d, gap, cid, (ox, oy) = cells(x, y, size, seed)
        v = level + (cid - 0.5) * 0.24 - (ox + oy * 1.6) / size * 0.2 + (vnoise(x / 2.3, y / 2.3, seed + 7) - 0.5) * 0.18
        v -= (y / max(1, h) - 0.45) * grad
        if gap < 1.5:
            if glow and vnoise(x / 9, y / 9, seed + 9) > 0.7: return rgba(glow)
            return pick(ramp, v * 0.35)
        return pick(ramp, v)
    return fn

def band(skin, seed):
    """The raised ring: lit leading edge, dark trailing edge."""
    ramp = skin['hide']
    def fn(x, y, w, h):
        v = 0.78 - x / max(1, w) * 0.35 + (vnoise(x / 3, y / 3, seed) - 0.5) * 0.3
        if (y // 9 + (x > w // 2)) % 2 == 0 and y % 9 == 0: v -= 0.35
        if x in (0, w - 1) or y in (0, h - 1): v -= 0.3
        return pick(ramp, v)
    return fn

def banded_faces(img, skin, rect_faces, seed):
    ramp = skin['hide']
    for name, rect in rect_faces.items():
        if name in ('front', 'back'):
            paint(img, rect, hide(skin, seed, 0.62, 0.1, 8))
            continue
        along_x = name in ('west', 'east')
        def fn(x, y, w, h, name=name, along_x=along_x):
            t = (x / w) if along_x else (y / h)
            if name == 'east': t = 1 - t
            v = 0.80 - t * 0.4 + (vnoise(x / 3, y / 3, seed) - 0.5) * 0.28
            if (x if not along_x else y) % 11 == 0: v -= 0.3
            if t > 0.82: v -= 0.25
            if t < 0.15: v += 0.1
            return pick(ramp, v)
        paint(img, rect, fn)

def bone(skin, seed, tip=None):
    ramp = skin['bone']
    def fn(x, y, w, h):
        v = 0.72 - y / max(1, h) * 0.3 + (vnoise(x / 2, y / 2, seed) - 0.5) * 0.25
        if x == 0 or y == h - 1: v -= 0.3
        if x % 5 == 2: v -= 0.12
        return pick(ramp, v)
    return fn

def flesh(seed):
    def fn(x, y, w, h):
        v = 0.55 + math.sin(y * 0.9 + vnoise(x / 4, y / 4, seed) * 4) * 0.18 + (vnoise(x / 2, y / 2, seed + 1) - 0.5) * 0.3
        if x in (0, w - 1) or y in (0, h - 1): v -= 0.25
        return pick(FLESH, v)
    return fn

def maw(skin):
    def fn(x, y, w, h):
        dx, dy = x + 0.5 - w / 2, y + 0.5 - h / 2
        r = math.hypot(dx, dy) / (w / 2); a = math.atan2(dy, dx)
        if r > 0.9:
            return hide(skin, 31, 0.66, 0.1, 9)(x, y, w, h)
        if r > 0.82: return pick(skin['hide'], 0.9 - (r - 0.82) * 8 + (vnoise(x / 2, y / 2, 3) - 0.5) * 0.2)
        for ring, count, length, twist in ((0.82, 26, 0.17, 0.0), (0.60, 19, 0.14, 0.5), (0.41, 13, 0.11, 0.0)):
            if ring - length <= r <= ring:
                f = (a / (2 * math.pi) * count + twist) % 1
                wide = (r - (ring - length)) / length * 0.42
                if abs(f - 0.5) < wide:
                    return pick(skin['bone'], 0.95 - (ring - r) / length * 0.2 - max(0, f - 0.5) * 1.4)
        depth = max(0, min(1, (r - 0.12) / 0.7))
        v = depth * 0.75 + (vnoise(a * 9, r * 14, 5) - 0.5) * 0.22
        for gum in (0.83, 0.61, 0.42):
            if abs(r - gum) < 0.028: v += 0.28
        return pick(FLESH, v) if r > 0.14 else rgba((8, 0, 4))
    return fn

def worm(name, skin, dead):
    img = Image.new('RGBA', (512 * S, 512 * S), CLEAR)
    f = faces(0, 0, 40, 40, 20)
    for i, (k, rect) in enumerate(f.items()):
        paint(img, rect, hide(skin, 40 + i, {'top': 0.62, 'bottom': 0.4}.get(k, 0.52), 0.25 if k in ('west', 'east') else 0.05, 13))
    lip = faces(124, 0, 44, 44, 5)
    for k, rect in lip.items(): paint(img, rect, band(skin, 8))
    paint(img, lip['front'], maw(skin)); paint(img, lip['back'], hide(skin, 12, 0.4))
    for rect in faces(286, 0, 4, 4, 8).values(): paint(img, rect, bone(skin, 2))
    for rect in faces(286, 14, 3, 3, 6).values(): paint(img, rect, bone(skin, 3))
    for rect in faces(312, 0, 4, 4, 10).values(): paint(img, rect, bone(skin, 4))
    for (u, v, w, h, d, inner) in ((344, 0, 16, 6, 18, 'bottom'), (200, 350, 16, 6, 18, 'top'),
                                   (416, 0, 6, 16, 18, 'west'), (280, 350, 6, 16, 18, 'east')):
        for k, rect in faces(u, v, w, h, d).items():
            paint(img, rect, flesh(20) if k == inner else hide(skin, 60, 0.6, 0.1, 9))
    for i in range(10):
        size = 38 - i * 3
        for k, rect in faces((i % 4) * 112, 64 + (i // 4) * 56, size, size, 16).items():
            level = {'top': 0.6, 'bottom': 0.72, 'front': 0.3, 'back': 0.25}.get(k, 0.5)
            paint(img, rect, hide(skin, 100 + i * 7 + len(k), level, 0.3 if k in ('west', 'east') else 0.04,
                                  15 if k == 'bottom' else 11))
        banded_faces(img, skin, faces((i % 5) * 96, 240 + (i // 5) * 52, size + 2, size + 2, 4), 200 + i)
    leather = [(52, 26, 14), (88, 46, 22), (124, 68, 34), (158, 96, 52)]
    for k, rect in faces(0, 350, 24, 4, 14).items():
        def strap(x, y, w, h):
            if x % 14 in (3, 4, 5): return pick([(110, 116, 128), (172, 178, 190), (224, 228, 236)], 0.9 - y / max(1, h) * 0.6)
            edge = y in (1, h - 2) and x % 3 == 0
            return pick(leather, 0.95 if edge else 0.55 + (vnoise(x / 3, y / 3, 9) - 0.5) * 0.4)
        paint(img, rect, strap)
    for rect in faces(100, 350, 8, 4, 9).values(): paint(img, rect, band(skin, 13))
    for rect in faces(150, 350, 4, 10, 4).values(): paint(img, rect, bone(skin, 6))
    if dead:
        alpha = img.getchannel('A')
        grey = img.convert('LA').convert('RGBA')
        img = Image.blend(img, grey, 0.55)
        img = Image.blend(img, Image.new('RGBA', img.size, (40, 30, 34, 255)), 0.18)
        img.putalpha(alpha)
    save(img, f'entity/{name}' + ('_dead' if dead else ''))

# ------------------------------------------------------------------ blocks
def tile(fn, size=16):
    img = Image.new('RGBA', (size, size))
    for x in range(size):
        for y in range(size): img.putpixel((x, y), fn(x, y))
    return img

SAND = {'dune_sand': [(182, 136, 76), (202, 158, 92), (218, 178, 108), (232, 196, 126), (244, 214, 150)],
        'ember_sand': [(130, 52, 30), (154, 66, 34), (176, 82, 40), (194, 98, 48), (212, 120, 62)],
        'bone_sand': [(150, 142, 124), (170, 162, 142), (188, 180, 160), (204, 197, 178), (220, 214, 196)]}
DUNE = [(116, 82, 52), (146, 106, 66), (174, 132, 84), (198, 158, 104), (218, 182, 126), (236, 204, 150)]
EMBER = [(78, 30, 24), (108, 44, 30), (138, 60, 38), (166, 78, 46), (190, 100, 58), (212, 126, 76)]
BONE = [(130, 118, 94), (164, 152, 122), (196, 184, 152), (218, 208, 178), (236, 228, 202), (250, 246, 226)]
TEMPLE = [(40, 26, 24), (62, 40, 34), (86, 56, 44), (108, 72, 54), (130, 90, 66), (152, 110, 80)]
WOOD = [(62, 38, 22), (92, 58, 32), (122, 80, 44), (150, 102, 58), (176, 126, 74), (198, 150, 94)]
BLUE = [(10, 60, 130), (16, 100, 180), (26, 144, 222), (60, 188, 246), (140, 228, 255), (225, 252, 255)]
IRON = [(58, 62, 74), (94, 100, 114), (136, 142, 156), (176, 182, 194), (214, 218, 228)]

def sand(ramp, seed):
    def fn(x, y):
        wave = math.sin((y + 1.6 * math.sin(x * math.pi / 8)) * math.pi / 4)
        v = 0.55 + wave * 0.16 + (vnoise(x / 4, y / 4, seed, 4) - 0.5) * 0.28 + (hsh(x, y, seed) - 0.5) * 0.3
        return pick(ramp, v)
    return tile(fn)

def strata(ramp, seed):
    def fn(x, y):
        band_y = y + int(vnoise(x / 4, y / 8, seed, 4) * 3 - 1)
        v = [0.62, 0.66, 0.7, 0.42, 0.55, 0.58, 0.8, 0.74, 0.5, 0.35, 0.6, 0.64, 0.68, 0.45, 0.72, 0.6][band_y % 16]
        return pick(ramp, v + (hsh(x, y, seed) - 0.5) * 0.2)
    return tile(fn)

def bricks(ramp, seed, rows=2):
    hgt = 16 // rows
    def fn(x, y):
        row = y // hgt; off = (row % 2) * 4; bx = (x + off) % 8; by = y % hgt; bid = hsh((x + off) // 8 % 2, row, seed)
        if by == hgt - 1 or bx == 7: return pick(ramp, 0.08 + hsh(x, y, seed) * 0.1)
        v = 0.55 + (bid - 0.5) * 0.25 + (vnoise(x / 2, y / 2, seed + 1, 8) - 0.5) * 0.3
        if by == 0 or bx == 0: v += 0.22
        if by == hgt - 2 or bx == 6: v -= 0.18
        return pick(ramp, v)
    return tile(fn)

def smooth(ramp, seed):
    def fn(x, y):
        v = 0.62 + (vnoise(x / 4, y / 4, seed, 4) - 0.5) * 0.22 + (hsh(x, y, seed) - 0.5) * 0.12
        if x == 0 or y == 0: v += 0.22
        if x == 15 or y == 15: v -= 0.32
        return pick(ramp, v)
    return tile(fn)

def stamp(img, rows, colours, x0=0, y0=0):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colours: img.putpixel((x + x0, y + y0), rgba(colours[ch]))
    return img

EYE = ['................', '................', '.....dddddd.....', '...dd......dd...', '..d...llll...d..',
       '..d..l....l..d..', '.d..l..dd..l..d.', '.d..l.dggd.l..d.', '.d..l.dggd.l..d.', '.d..l..dd..l..d.',
       '..d..l....l..d..', '..d...llll...d..', '...dd......dd...', '.....dddddd.....', '................', '................']

def blocks():
    for i, (n, r) in enumerate(SAND.items()): save(sand(r, 3 + i), f'block/{n}')
    def earth(x, y):
        d, gap, cid, o = cells(x, y, 5.33, 8, 3)
        ramp = [(104, 82, 62), (134, 108, 82), (160, 132, 102), (182, 156, 122), (200, 176, 142)]
        return pick(ramp, 0.05 if gap < 0.9 else 0.6 + (cid - 0.5) * 0.3 - (o[0] + o[1]) * 0.05)
    save(tile(earth), 'block/cracked_earth')
    save(strata(DUNE, 11), 'block/dune_stone'); save(strata(EMBER, 12), 'block/ember_stone')
    save(smooth(DUNE, 13), 'block/smooth_dune_stone')
    save(bricks(DUNE, 14), 'block/dune_bricks'); save(bricks(EMBER, 15, 4), 'block/ember_bricks')
    save(bricks(BONE, 16), 'block/bone_bricks'); save(bricks(TEMPLE, 17), 'block/temple_brick')
    save(stamp(smooth(DUNE, 18), EYE, {'d': DUNE[1], 'l': DUNE[5], 'g': (60, 200, 230)}), 'block/carved_dune_stone')
    save(stamp(smooth(TEMPLE, 19), EYE, {'d': (20, 108, 132), 'l': (96, 226, 240), 'g': (220, 255, 255)}), 'block/temple_glyph')
    def pillar(x, y):
        v = [0.3, 0.55, 0.85, 0.7, 0.5, 0.2, 0.6, 0.9, 0.7, 0.5, 0.2, 0.55, 0.85, 0.7, 0.5, 0.25][x] + (hsh(x, y, 20) - 0.5) * 0.18
        if y in (0, 1): v = 0.85 - y * 0.2
        if y in (2, 15): v = 0.2
        if y == 14: v = 0.75
        return pick(DUNE, v)
    save(tile(pillar), 'block/dune_pillar')
    def rings(ramp, seed):
        def fn(x, y):
            r = max(abs(x - 7.5), abs(y - 7.5))
            v = 0.3 if int(r) in (2, 5) else 0.68
            if r > 6.6: v = 0.45
            return pick(ramp, v + (hsh(x, y, seed) - 0.5) * 0.2)
        return tile(fn)
    save(rings(DUNE, 21), 'block/dune_pillar_top')
    def bone_side(x, y):
        v = 0.66 + (vnoise(x / 1.3, y / 6, 22, 16) - 0.5) * 0.45
        if y % 16 in (0, 15): v -= 0.25
        if x in (0, 15): v -= 0.15
        if hsh(x, y, 23) > 0.95: v -= 0.3
        return pick(BONE, v)
    save(tile(bone_side), 'block/worm_bone')
    def bone_top(x, y):
        # pale cut bone with a soft marrow, no hard ring, so rows of them do not look dotted
        r = math.hypot(x - 7.5, y - 7.5)
        v = 0.66 + (vnoise(x / 2.5, y / 2.5, 25, 16) - 0.5) * 0.3
        if r < 4: v -= 0.22 + (0.18 if hsh(x, y, 24) > 0.7 else 0)
        if x in (0, 15) or y in (0, 15): v -= 0.12
        return pick(BONE, v)
    save(tile(bone_top), 'block/worm_bone_top')
    def bark(x, y):
        fy = (y + abs((x % 8) - 4)) % 4
        v = [0.75, 0.55, 0.4, 0.12][fy] + (hsh(x, y, 26) - 0.5) * 0.2
        return pick(WOOD, v)
    save(tile(bark), 'block/palm_log'); save(rings(WOOD, 27), 'block/palm_log_top')
    def planks(x, y):
        row = y // 4; v = 0.62 + (hsh(row, 0, 28) - 0.5) * 0.25 + (vnoise(x / 5, y / 1.2, 29) - 0.5) * 0.35
        if y % 4 == 3: v = 0.15
        if x == (row * 7 + 3) % 16: v = 0.2
        if y % 4 == 1 and x in ((row * 7 + 5) % 16, (row * 7 + 1) % 16): v = 0.05
        return pick(WOOD, v)
    save(tile(planks), 'block/palm_planks')
    leaves = [(24, 76, 34), (38, 104, 40), (58, 134, 46), (88, 164, 54), (128, 192, 66)]
    def leaf(x, y):
        k = (x + y * 2) % 7; k2 = (x * 2 - y) % 9
        if (k == 0 and hsh(x, y, 30) > 0.25) or (k2 == 0 and hsh(x, y, 31) > 0.6): return CLEAR
        return pick(leaves, 0.25 + k / 7 * 0.6 + (hsh(x, y, 32) - 0.5) * 0.25)
    save(tile(leaf), 'block/palm_leaves')
    hides = [(74, 46, 32), (112, 72, 46), (148, 100, 62), (182, 134, 84), (212, 168, 112)]
    def scales(x, y):
        row = y // 4; bx = (x + (row % 2) * 4) % 8; by = y % 4
        edge = by == 3 or (by == 2 and bx in (0, 7))
        v = 0.1 if edge else 0.8 - by * 0.18 - abs(bx - 3.5) * 0.05 + (hsh(x, y, 33) - 0.5) * 0.15
        return pick(hides, v)
    save(tile(scales), 'block/worm_hide_block')
    def cloth(x, y):
        stripe = y in (3, 4, 11, 12)
        ramp = [(98, 30, 24), (134, 44, 30), (168, 62, 38), (192, 86, 50)] if stripe else \
               [(150, 112, 72), (178, 140, 94), (202, 168, 118), (222, 192, 142)]
        v = 0.55 + ((x + y) % 2) * 0.2 - 0.1 + (vnoise(x / 4, y / 4, 34, 4) - 0.5) * 0.35
        if x in (0, 15): v = 0.1 if y % 3 else 0.9
        return pick(ramp, v)
    save(tile(cloth), 'block/worm_tarp')
    save(tile(lambda x, y: pick(WOOD, [0.2, 0.75, 0.55, 0.3][x % 4] + (0.3 if y % 7 == 0 else 0) + (hsh(x, y, 35) - 0.5) * 0.15)),
         'block/tarp_pole')
    def lure(x, y):
        v = 0.6 + (hsh(x // 2, y, 36) - 0.5) * 0.2
        if x % 5 == 0 or y % 6 == 0: v = 0.2
        if x % 5 == 1 or y % 6 == 1: v = 0.9
        if 6 <= x <= 9 and 6 <= y <= 9: return pick(BLUE, 0.6 + (hsh(x, y, 37) - 0.5) * 0.4)
        return pick(IRON, v)
    save(tile(lure), 'block/lure_thumper')
    def lantern(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        if x in (0, 15) or y in (0, 15) or x in (7, 8) and (y < 3 or y > 12): return pick(IRON, 0.2)
        if x in (1, 14) or y in (1, 14): return pick(IRON, 0.65)
        return pick(BLUE, 1.0 - r / 9 + (vnoise(x / 3, y / 3, 38) - 0.5) * 0.35)
    save(tile(lantern), 'block/nectar_lantern')
    def glass(x, y):
        if x in (0, 15) or y in (0, 15): return (232, 200, 138, 255)
        if (x - y) in (2, 3, -6) and 2 < x < 12: return (255, 244, 214, 150)
        return (244, 214, 150, 52)
    save(tile(glass), 'block/sand_glass')
    def lamp(x, y):
        r = max(abs(x - 7.5), abs(y - 7.5))
        if r > 6.6: return pick(TEMPLE, 0.3 + (0.5 if x == 0 or y == 0 else 0))
        if r > 5.6: return pick(TEMPLE, 0.1)
        if x in (7, 8) or y in (7, 8): return pick(TEMPLE, 0.45)
        return pick([(196, 108, 30), (236, 158, 46), (255, 202, 84), (255, 236, 150), (255, 252, 214)],
                    1.1 - math.hypot(x - 7.5, y - 7.5) / 8)
    save(tile(lamp), 'block/temple_lamp')
    save(stamp(smooth([(20, 12, 24), (34, 22, 38), (48, 32, 52), (62, 44, 66), (80, 58, 82)], 39), EYE,
               {'d': (214, 170, 80), 'l': (255, 224, 140), 'g': (90, 225, 255)}), 'block/rift_altar_top')
    save(bricks([(20, 12, 24), (34, 22, 38), (48, 32, 52), (62, 44, 66), (80, 58, 82), (214, 170, 80)], 40), 'block/rift_altar')

    def plant(name, rows, colours):
        save(stamp(Image.new('RGBA', (16, 16), CLEAR), rows, colours), f'block/{name}')
    plant('dry_shrub', ['................', '................', '................', '..a.......a.....', '...a..a...b...a.',
          '.a..b.a..b...a..', '..b..b..b...b...', '..ab..b.b..b..a.', '....b.bbb.b..b..', '.a...bbcbb..b...', '..bb..bcb.bb....',
          '....bbccccb.....', '......bcc.......', '......ccb.......', '.......cc.......', '......cccc......'],
          {'a': (176, 136, 88), 'b': (134, 96, 58), 'c': (92, 62, 38)})
    plant('desert_bloom', ['................', '................', '................', '.....pp.........', '....pqqp...pp...',
          '....pqyqp.pqqp..', '....ppqp..pqyp..', '.....gp....pp...', '......g....g....', '..pp..g...g.....', '.pqyp.gg.gg.....',
          '..pp...ggg..l...', '....g..gg..ll...', '.....g.gg.ll....', '....lllgglll....', '...ll..gg..ll...'],
          {'p': (214, 62, 130), 'q': (246, 122, 168), 'y': (255, 222, 90), 'g': (96, 126, 58), 'l': (126, 160, 70)})
    plant('oasis_reed', ['...b.........b..', '...b.....b...b..', '...b..a..b...a..', '.a.a..a..a..a...', '.a..a.a..a..a...',
          '.a..a.c.a...a.a.', '..a.c.a.a..ac.a.', '..a.a.a.a..a..c.', '..c.a..ac..a.a..', '...aa..aa.ca.a..', '...aa..aa.a.aa..',
          '...cac.a..a.a...', '....ac.ac.acc...', '....cacac.cac...', '....cccccccc....', '.....cccccc.....'],
          {'a': (86, 156, 80), 'b': (150, 92, 48), 'c': (48, 104, 60)})
    plant('spine_cactus', ['................', '......f.........', '.....ffs........', '......aa........', '....saaabs......',
          '.....aaab.......', '..aa.aaab...s...', '..aasaaab..aa...', '.saa.aaabs.aab..', '..aaaaaab..aab..', '...aaaaabsaaab..',
          '....saaabaaab...', '.....aaabbbb....', '....saaabs......', '.....aaab.......', '.....aaab.......'],
          {'a': (80, 144, 78), 'b': (46, 100, 58), 's': (242, 236, 200), 'f': (240, 96, 70)})
    plant('bone_spike', ['................', '................', '.......d........', '.......d........', '......dc........',
          '......dcb.......', '......dcb.......', '.....ddcb....d..', '..d..dccb...dc..', '..dc.dccb...dcb.', '..dcbdccbb.dccb.',
          '.ddcbdccbb.dccb.', '.dccbdccbbddccbb', 'ddccbdccbbdccbbb', 'dccbbdccbbdccbbb', 'cbbbbbbbbbbbbbbb'],
          {'d': BONE[5], 'c': BONE[3], 'b': BONE[1]})
    plant('nectar_crystal', ['................', '................', '.......e........', '......eed.......', '......edc.......',
          '..e...edc.......', '..ed..edc...e...', '..edc.edc..ed...', '...dc.edc..edc..', '...dcbedcbedc...', '....cbedcbdc....',
          '..e.cbedcbc..e..', '..edbbedcbbbed..', '...dbbbdcbbbd...', '..aabbbbbbbbaa..', '.aaaaaaaaaaaaaa.'],
          {'e': BLUE[5], 'd': BLUE[4], 'c': BLUE[3], 'b': BLUE[2], 'a': (90, 82, 96)})

    for name, size in (('nectar_still', 16), ('nectar_flow', 32)):
        frames = 20
        img = Image.new('RGBA', (size, size * frames))
        for f in range(frames):
            for x in range(size):
                for y in range(size):
                    t = f / frames * 2 * math.pi
                    wx = x + math.sin(y * 2 * math.pi / 16 + t) * 2
                    wy = y + math.cos(x * 2 * math.pi / 16 + t) * 2 - (f * 16 / frames if size == 32 else 0)
                    d, gap, cid, o = cells(wx % 16, wy % 16, 5.33, 44, 3)
                    v = 0.36 + d / 12 + (0.34 if gap < 0.8 else 0)
                    img.putpixel((x, y + f * size), pick(BLUE, v, 232))
        save(img, f'block/{name}')
        json.dump({'animation': {'frametime': 3, 'interpolate': True}}, open(f'{ROOT}/block/{name}.png.mcmeta', 'w'))

# ------------------------------------------------------------------ items
def shades(*c): return {k: v for k, v in zip('1234', c)}
def icon(name, rows, colours):
    img = Image.new('RGBA', (16, 16), CLEAR)
    stamp(img, [r.ljust(16, '.')[:16] for r in (rows + ['.' * 16] * 16)[:16]], colours)
    out = img.copy()
    for x in range(16):
        for y in range(16):
            if img.getpixel((x, y))[3]: continue
            near = [img.getpixel((x + a, y + b)) for a, b in ((0, -1), (-1, 0), (1, 0), (0, 1))
                    if 0 <= x + a < 16 and 0 <= y + b < 16 and img.getpixel((x + a, y + b))[3]]
            if near: out.putpixel((x, y), (near[0][0] * 3 // 10, near[0][1] * 2 // 10, near[0][2] * 2 // 10, 255))
    save(out, f'item/{name}')

SWORD = ['', '............443', '...........4332', '..........43321', '.........43321', '........43321', '.......43321',
         '..ab..43321', '..bab43321', '...baa321', '....baa1', '...yxbaaa', '..yxy..baa', '.cxy.....b', '.cc', '']
DAGGER = ['', '', '', '...........443', '..........4332', '.........43321', '........43321', '...ab..43321', '...bab3321',
          '....baa21', '.....baa', '....yxbaa', '...yxy..b', '..cxy', '..cc']
SPEAR = ['', '..........4443', '..........44332', '.........44332', '.........4332', '........a.321', '.......baa.1',
         '........ba', '.......yx', '......yx', '.....yx', '....yx', '...yx', '..yx', '.yx', '']
PICK = ['', '......4444', '....44333333', '...4322222233x', '..432......2xy', '..31......xy33', '..1......xy.23',
        '........xy..23', '.......xy...22', '......xy....21', '.....xy......1', '....xy', '...xy', '..xy', '.xy']
AXE = ['', '.........44', '........4332', '.......43332x', '......433332xy', '.......2232xy43', '.........2xy432',
       '.........xy.21', '........xy', '.......xy', '......xy', '.....xy', '....xy', '...xy', '..xy']
SHOVEL = ['', '..........444', '.........43332', '........433321', '........33321', '.........x21', '........xy',
          '.......xy', '......xy', '.....xy', '....xy', '..xxy', '.x.xy', '.x..x', '..xx']
TOOTH = ['', '...3333', '..344443', '..34444332', '..2344443321', '...23444332', '.....2344321', '......234321',
         '.......23321', '........2321', '.........221', '.........221', '..........21', '..........1', '..........1']
SKIN = ['', '....22....33', '...2332..2332', '..233332233332', '..233333333332', '...2221122212', '...3344334433',
        '..233333333332', '..221122112211', '..334433443344', '...3333333333', '..233322223332', '..2332....2332', '...22......22']
BUCKET = ['', '.....aaaaaa', '....a......a', '...a........a', '...a........a', '..bbbbbbbbbbbb', '..c4444333333c',
          '..cb33322222bc', '...cbbbbbbbbc', '...ccbbaabbbc', '...ccbbaabbbc', '....ccbaabbc', '....ccbbbbbc', '.....cccccc']
PAIL = ['', '......3333', '....33444433', '....3xzzzzx3', '...34zxzzxz43', '...23zzzzzz32', '..bbbxzzzzxbbb',
        '..cbbbbbbbbbbc', '..caaaaaaaaaac', '...cbbbbbbbbc', '...cbbaabbbbc', '...cbbaabbbbc', '....cbbbbbbc', '....cccccccc']
HEART = ['', '..333......333', '.34443....34443', '.3422443333442', '.342bbbbbbbb243', '.34bccddddccb43', '..3bcdeeddccb3',
         '..3bcdeddccbb3', '...3bccccccb3', '...23bccccb32', '....23bbbb32', '.....233332', '......2332', '.......22']
COMPASS = ['', '.....333333', '...3344444433', '..34zzzzzzzz43', '.34zzzzzzzrzz43', '.3zzzzzzzrrzzz3', '34zzzzzzrrzzzz43',
           '34zzzzzxxzzzzz43', '34zzzzwwzzzzzz42', '.3zzzwwzzzzzzz2', '.34zwzzzzzzzz42', '..34zzzzzzzz42', '...2344444432', '.....222222']
BAIT = ['', '', '......gg', '.....g4g..g', '......g..g4g', '.....2333.g', '...23344332', '..2334444332', '..233yy33y32',
        '..2333333332', '...22333y322', '.....222222']
HARNESS = ['', '.....bbbbbb', '....b333333b', '...b32222223b', '..b32......23b', '..32........23', '..32...aa...23',
           '..333aaaaaa333', '..222a4444a222', '..32..aaaa..23', '..32........23', '..ab........ba', '..aa........aa']
WHISTLE = ['', '', '..........44', '.........4332', '........4332', '.......4332', '......4332', '....aa332', '...abbaa',
           '...ab.ba', '...abbba', '....aaa.c', '.........c', '..........c']
THUMPER = ['', '....44444444', '....33333333', '....22222222', '.......ab', '.......ab', '.......ab', '.......ab',
           '....bbbbbbbb', '....b333333b', '....b2zzzz2b', '....bbbbbbbb', '...ab.ab.ba', '..ab..ab...ba', '.ab...ab....ba']
EGG = ['', '', '......3333', '.....344433', '....34444332', '....3443x332', '...343xx33332', '...3433333x32',
       '...33333x3322', '...333x3333x2', '...23333333x2', '....22333322', '.....222222']
MEAT = ['', '', '.....2222', '...22333322', '..2334444332', '..234a4443322', '..2344aa443322', '...23444aa3332',
        '....2333444a32', '.....223333332', '.......2222322', '..........22bb', '...........bbbb', '............bb']
DATES = ['', '......c', '.......c', '......cccc', '.....c.c..c', '....33.33..33', '...3443443.343', '...3432432.332',
         '...2322322.232', '....22.22...22', '......33.33', '.....34433443', '.....33223322', '......22..22']
FLASK = ['', '......cccc', '......bbbb', '......a..a', '......a..a', '.....a....a', '....a444444a', '...a34333333a',
         '..a3433333332a', '..a3333333322a', '..a2333333222a', '...a22222222a', '....aaaaaaaa']
HOOD = ['', '', '.....333333', '...3344444433', '..344333333443', '..343222222343', '..332......233', '..32........23',
        '..32........23', '..22........22', '..aa........aa']
COAT = ['', '..333......333', '.34443....34443', '.3434433334434', '.334aaaaaaaa433', '.23344444444332', '..2.34333343.2',
        '....34aaaa43', '....34444443', '....34333343', '....34444443', '....23333332', '....22222222']
LEGS = ['', '', '....aaaaaaaa', '....34444443', '....34333343', '....3443.443', '....343..343', '....343..343',
        '....343..343', '....aaa..aaa', '....343..343', '....333..333', '....222..222']
BOOTS = ['', '', '', '', '..333......333', '..343......343', '..343......343', '..aaa......aaa', '.3443......3443',
         '34443......34443', '23332......23332']

def items():
    ivory = shades((150, 122, 88), (196, 174, 132), (232, 218, 178), (253, 248, 224))
    gold = shades((150, 94, 30), (204, 142, 40), (244, 196, 70), (255, 238, 160))
    steel = shades(*IRON[:4])
    leather = shades((90, 50, 30), (130, 80, 48), (170, 114, 70), (204, 150, 98))
    grip = {'x': (132, 72, 42), 'y': (84, 44, 28), 'c': (214, 170, 80)}
    fancy = {'x': (128, 58, 170), 'y': (78, 30, 112), 'c': (110, 232, 255)}
    guard = {'a': (176, 60, 40), 'b': (112, 34, 28)}
    fguard = {'a': (90, 225, 255), 'b': (36, 120, 176)}
    icon('tooth_sword', SWORD, {**ivory, **guard, **grip}); icon('grandfather_blade', SWORD, {**gold, **fguard, **fancy})
    icon('tooth_dagger', DAGGER, {**ivory, **guard, **grip})
    icon('tooth_spear', SPEAR, {**ivory, **guard, **grip}); icon('grandfather_spear', SPEAR, {**gold, **fguard, **fancy})
    tools = {**ivory, 'x': WOOD[3], 'y': WOOD[1]}
    icon('tooth_pickaxe', PICK, tools); icon('tooth_axe', AXE, tools); icon('tooth_shovel', SHOVEL, tools)
    icon('worm_tooth', TOOTH, ivory); icon('grandfather_tooth', TOOTH, gold)
    icon('worm_skin', SKIN, leather)
    metal = {'a': (112, 118, 132), 'b': (170, 176, 190), 'c': (72, 76, 90)}
    icon('nectar_bucket', BUCKET, {**metal, **shades(BLUE[1], BLUE[2], BLUE[3], BLUE[4])})
    for n in ('dune', 'ember', 'slate'):
        h = SKINS[n]['hide']
        icon(f'{n}_wormling_pail', PAIL, {**metal, **shades(h[1], h[2], h[3], h[4]), 'x': (248, 240, 214), 'z': (84, 14, 28)})
    for n, sk in SKINS.items():
        h = sk['hide']
        icon(f'{n}_worm_spawn_egg', EGG, {**shades(h[0], h[1], h[3], h[4]), 'x': sk['glow'] or sk['bone'][3]})
    icon('dune_heart', HEART, {**gold, 'b': BLUE[0], 'c': BLUE[2], 'd': BLUE[3], 'e': BLUE[5]})
    icon('tremor_compass', COMPASS, {**gold, 'z': (58, 36, 40), 'r': (240, 70, 50), 'x': (240, 240, 240), 'w': (150, 160, 180)})
    icon('worm_bait', BAIT, {**leather, 'g': (86, 156, 70), 'y': (244, 200, 70)})
    icon('worm_harness', HARNESS, {**leather, 'a': (196, 202, 214), 'b': (84, 46, 28)})
    icon('worm_whistle', WHISTLE, {**ivory, 'a': (204, 142, 40), 'b': (244, 196, 70), 'c': (176, 60, 40)})
    icon('thumper', THUMPER, {**steel, 'a': IRON[1], 'b': IRON[3], 'z': BLUE[3]})
    icon('netherite_thumper', THUMPER, {**gold, 'a': (60, 48, 54), 'b': (108, 90, 96), 'z': BLUE[4]})
    icon('raw_worm_meat', MEAT, {**shades((120, 34, 50), (170, 56, 70), (206, 88, 94), (232, 130, 126)), 'a': (246, 206, 190), 'b': BONE[4]})
    icon('cooked_worm_meat', MEAT, {**shades((72, 36, 22), (112, 58, 30), (150, 86, 42), (188, 122, 62)), 'a': (222, 170, 104), 'b': BONE[4]})
    icon('dates', DATES, {**shades((64, 26, 14), (104, 46, 22), (152, 76, 30), (200, 118, 48)), 'c': (96, 130, 56)})
    icon('nectar_flask', FLASK, {**shades(BLUE[1], BLUE[2], BLUE[3], BLUE[5]), 'a': (200, 224, 236), 'b': (170, 124, 80), 'c': (124, 84, 52)})
    armour = {**leather, 'a': (232, 218, 178)}
    for n, rows in (('wormhide_hood', HOOD), ('wormhide_coat', COAT), ('wormhide_leggings', LEGS), ('wormhide_boots', BOOTS)):
        icon(n, rows, armour)

def armour_layers():
    ramp = [(74, 44, 28), (112, 70, 44), (148, 100, 62), (180, 132, 82), (208, 164, 108)]
    def scale(x, y, trim=False):
        row = y // 3; bx = (x + (row % 2) * 2) % 4
        v = 0.15 if y % 3 == 2 and bx in (0, 3) else 0.75 - (y % 3) * 0.2 + (hsh(x, y, 50) - 0.5) * 0.2
        return rgba((226, 212, 170)) if trim else pick(ramp, v)
    def box(img, u, v, w, h, d, keep, trims=()):
        for (x0, y0, fw, fh, name) in ((u + d, v, w, d, 'top'), (u + d + w, v, w, d, 'bottom'), (u, v + d, d, h, 'side'),
                                       (u + d, v + d, w, h, 'front'), (u + d + w, v + d, d, h, 'side'),
                                       (u + 2 * d + w, v + d, w, h, 'back')):
            for x in range(fw):
                for y in range(fh):
                    if keep(name, x, y): img.putpixel((x0 + x, y0 + y), scale(x0 + x, y0 + y, name not in ('top', 'bottom') and y in trims))
    top = Image.new('RGBA', (64, 32), CLEAR)
    box(top, 0, 0, 8, 8, 8, lambda n, x, y: n != 'bottom' and not (n == 'front' and y >= 3 and 1 <= x <= 6) and not (n == 'side' and y >= 7), (2,))
    box(top, 16, 16, 8, 12, 4, lambda n, x, y: True, (0, 7))
    box(top, 40, 16, 4, 12, 4, lambda n, x, y: n == 'top' or n != 'bottom' and y < 7, (6,))
    box(top, 0, 16, 4, 12, 4, lambda n, x, y: n == 'bottom' or n != 'top' and y >= 7, (7,))
    save(top, 'entity/equipment/humanoid/wormhide')
    low = Image.new('RGBA', (64, 32), CLEAR)
    box(low, 16, 16, 8, 12, 4, lambda n, x, y: n not in ('top', 'bottom') and y >= 8, (8,))
    box(low, 0, 16, 4, 12, 4, lambda n, x, y: n != 'bottom' and (n == 'top' or y < 9), (6,))
    save(low, 'entity/equipment/humanoid_leggings/wormhide')

if __name__ == '__main__':
    for n, sk in SKINS.items():
        worm(n, sk, False); worm(n, sk, True)
    blocks(); items(); armour_layers()
