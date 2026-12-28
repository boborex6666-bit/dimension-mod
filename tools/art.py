"""Generates every texture and the block/item JSON. Run from the repo root."""
import json, math, os, random
from PIL import Image
A = 'src/main/resources/assets/amberreach'
D = 'src/main/resources/data'

def rgb(h): return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)
def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True); img.save(path)
def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w').write(json.dumps(obj, indent=1))

STONE = [rgb(c) for c in ('5a2a1c', '7d3a22', 'a1522a', 'c06d33', 'd98c45')]
SAND = [rgb(c) for c in ('b4632f', 'c4733a', 'd28446', 'dd9554')]
GOLD = [rgb(c) for c in ('a86a10', 'e0a020', 'ffd24a', 'fff2a8')]
TEAL = [rgb(c) for c in ('0b5560', '14909a', '3fd8d0', 'c8fff6')]

def noise(pal, seed, w=16, h=16):
    r = random.Random(seed); im = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h): im.putpixel((x, y), r.choice(pal))
    return im

def ringstone():
    im = Image.new('RGBA', (16, 16)); r = random.Random(1)
    for x in range(16):
        for y in range(16):
            band = (y + int(1.5 * math.sin(x * math.pi / 8))) % 16 // 4
            i = [1, 2, 3, 2][band] + r.choice((0, 0, 0, -1, 1))
            if (y + int(1.5 * math.sin(x * math.pi / 8))) % 4 == 0: i = 0
            im.putpixel((x, y), STONE[max(0, min(4, i))])
    return im

def rune():
    im = ringstone()
    for x in range(16):
        for y in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 4.2 <= d <= 5.8: im.putpixel((x, y), GOLD[2 if d < 5 else 1])
            if d <= 1.6: im.putpixel((x, y), GOLD[3])
    return im

def glass():
    im = Image.new('RGBA', (16, 16), (255, 176, 40, 70))
    for i in range(16):
        for p in ((i, 0), (i, 15), (0, i), (15, i)): im.putpixel(p, (240, 160, 30, 255))
    for i in range(3, 8): im.putpixel((i, 10 - i), (255, 244, 190, 210))
    return im

def shard_block():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for cx, top, h in ((4, 6, 10), (9, 1, 15), (13, 8, 8), (7, 10, 6)):
        for y in range(top, top + h):
            half = min(2, (y - top) // 2 + 0)
            for x in range(cx - half, cx + half + 1):
                if 0 <= x < 16 and 0 <= y < 16:
                    im.putpixel((x, y), TEAL[3 if x == cx - half else 2 if x <= cx else 1])
    return im

def urn(top):
    im = ringstone()
    for x in range(16):
        for y in range(16):
            if top:
                d = max(abs(x - 7.5), abs(y - 7.5))
                if d < 4: im.putpixel((x, y), rgb('2a120c'))
                elif d < 6: im.putpixel((x, y), GOLD[1])
            elif y in (3, 4, 12): im.putpixel((x, y), GOLD[2 if y == 3 else 1])
            elif y in (7, 8) and x % 4 in (1, 2): im.putpixel((x, y), TEAL[2])
    return im

def art(rows, pal):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), rows
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.': im.putpixel((x, y), rgb(pal[c]))
    return im

def pix(fn):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            c = fn(x, y)
            if c: im.putpixel((x, y), c)
    return im

def ring_px(x, y, cx, cy, r, t=1.0):
    d = math.hypot(x - cx, y - cy)
    if abs(d - r) <= t: return GOLD[3 if x + y < cx + cy - 3 else 2 if x + y < cx + cy + 2 else 1]
    if abs(d - r) <= t + .7: return rgb('5a3306')

def key(x, y):
    c = ring_px(x, y, 5, 5, 3.4)
    if c: return c
    if math.hypot(x - 5, y - 5) <= 1.4: return TEAL[2]
    if 7 <= x <= 13 and y in (x, x + 1): return GOLD[2 if y == x else 1]
    if (x, y) in ((13, 11), (14, 12), (11, 9), (12, 8)): return GOLD[1]

def shard(x, y):
    d = abs((x - y) - 0) ; s = x + y
    half = 4 - abs(s - 15) / 2.2
    u = x - (15 - y)
    if abs(u) <= half and 2 <= y <= 14: return TEAL[3 if u < -1 else 2 if u <= 0 else 1]
    if abs(u) <= half + 1 and 1 <= y <= 15: return TEAL[0]

def blade(x, y):
    u = x + y - 15
    if 5 <= x <= 14 and abs(u) <= 1: return (TEAL[3], GOLD[3], GOLD[2])[u + 1]
    if 5 <= x <= 15 and abs(u) == 2: return rgb('5a3306')
    c = ring_px(x, y, 5, 10, 2.8, .6)
    if c: return c
    if 0 <= x <= 3 and abs(u) <= 0: return STONE[1]
    if (x, y) == (1, 15): return TEAL[2]

def charm(x, y):
    c = ring_px(x, y, 7.5, 9, 5, .9)
    if c: return c
    if math.hypot(x - 7.5, y - 9) <= 2.4: return TEAL[3 if x < 7 and y < 9 else 2]
    if y <= 3 and x in (6, 9): return GOLD[1]
    if y == 1 and 6 <= x <= 9: return GOLD[2]

def core(x, y):
    d = math.hypot(x - 7.5, y - 7.5)
    if d <= 2.5: return TEAL[3]
    if d <= 4: return TEAL[2]
    if 5.3 <= d <= 7 : return GOLD[2 if x + y < 15 else 1]

blocks = {'ringstone': ringstone(), 'rune_ringstone': rune(), 'amber_glass': glass(),
          'sunshard_cluster': shard_block(), 'amber_sand': noise(SAND, 2)}
for n, im in blocks.items():
    save(im, f'{A}/textures/block/{n}.png')
    kind, slot = ('cross', 'cross') if n == 'sunshard_cluster' else ('cube_all', 'all')
    dump(f'{A}/models/block/{n}.json', {'parent': f'minecraft:block/{kind}', 'textures': {slot: f'amberreach:block/{n}'}})
save(urn(False), f'{A}/textures/block/amber_urn.png'); save(urn(True), f'{A}/textures/block/amber_urn_top.png')
dump(f'{A}/models/block/amber_urn.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
    'side': 'amberreach:block/amber_urn', 'top': 'amberreach:block/amber_urn_top', 'bottom': 'amberreach:block/ringstone'}})
all_blocks = list(blocks) + ['amber_urn']
for n in all_blocks:
    dump(f'{A}/blockstates/{n}.json', {'variants': {'': {'model': f'amberreach:block/{n}'}}})
    dump(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'amberreach:block/{n}'}})
    drop = 'amberreach:' + n
    pool = {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': drop}]}
    if n == 'sunshard_cluster':
        pool['entries'] = [{'type': 'minecraft:item', 'name': 'amberreach:sunshard',
                            'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 2}}]}]
    if n == 'amber_urn':
        pool['rolls'] = 3
        pool['entries'] = [{'type': 'minecraft:item', 'name': i, 'weight': w} for i, w in
                           (('amberreach:sunshard', 5), ('minecraft:gold_ingot', 2), ('minecraft:bread', 3), ('minecraft:golden_carrot', 2))]
    dump(f'{D}/amberreach/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [pool]})
dump(f'{D}/minecraft/tags/block/mineable/pickaxe.json', {'values': [f'amberreach:{n}' for n in ('ringstone', 'rune_ringstone', 'amber_urn', 'sunshard_cluster')]})
dump(f'{D}/minecraft/tags/block/mineable/shovel.json', {'values': ['amberreach:amber_sand']})

items = {'ring_key': pix(key), 'sunshard': pix(shard), 'halo_blade': pix(blade), 'orbit_charm': pix(charm), 'keeper_core': pix(core)}
for n, im in items.items():
    save(im, f'{A}/textures/item/{n}.png')
    parent = 'minecraft:item/handheld' if n == 'halo_blade' else 'minecraft:item/generated'
    dump(f'{A}/models/item/{n}.json', {'parent': parent, 'textures': {'layer0': f'amberreach:item/{n}'}})
    dump(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'amberreach:item/{n}'}})

def recipe(n, pattern, keys):
    dump(f'{D}/amberreach/recipe/{n}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment',
         'pattern': pattern, 'key': keys, 'result': {'id': f'amberreach:{n}', 'count': 1}})
recipe('ring_key', [' C ', 'C C', ' C '], {'C': 'minecraft:copper_ingot'})
recipe('halo_blade', [' S ', ' S ', ' K '], {'S': 'amberreach:sunshard', 'K': 'minecraft:stick'})
recipe('orbit_charm', [' S ', 'SKS', ' S '], {'S': 'amberreach:sunshard', 'K': 'amberreach:keeper_core'})
for mob, item, lo, hi in (('shardling', 'sunshard', 0, 2), ('keeper', 'keeper_core', 1, 1), ('strider', 'sunshard', 0, 1)):
    dump(f'{D}/amberreach/loot_table/entities/{mob}.json', {'type': 'minecraft:entity', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': f'amberreach:{item}', 'functions': [{'function': 'minecraft:set_count',
         'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]}]}]})

# Entity skins (64x64). Boxes: (u, v, w, h, d) must match the models in Java.
def skin(name, seed, boxes, eyes, eye_col):
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); r = random.Random(seed)
    for (u, v, w, h, d, pal) in boxes:
        faces = [(u+d, v, w, d), (u+d+w, v, w, d), (u, v+d, d, h), (u+d, v+d, w, h), (u+d+w, v+d, d, h), (u+d+w+d, v+d, w, h)]
        for fx, fy, fw, fh in faces:
            for x in range(fw):
                for y in range(fh):
                    edge = x in (0, fw-1) or y in (0, fh-1)
                    im.putpixel((fx+x, fy+y), pal[0] if edge else r.choice(pal[1:3]))
    for (x, y, w, h) in eyes:
        for i in range(w):
            for j in range(h): im.putpixel((x+i, y+j), eye_col)
    save(im, f'{A}/textures/entity/{name}.png')

# shardling: core 8x8x8 at (0,0), shards 2x6x2 at (32,0)
skin('shardling', 7, [(0,0,8,8,8,STONE), (32,0,2,6,2,[TEAL[1], TEAL[2], TEAL[3]])], [(10,11,1,2),(13,11,1,2),(11,14,2,1)], TEAL[3])
# keeper: torso 14x14x8, head 8x8x8, arm 5x18x5, halo bar 18x2x2
skin('keeper', 8, [(0,0,14,14,8,STONE), (0,22,8,8,8,STONE), (44,0,5,18,5,GOLD), (0,40,18,2,2,GOLD)],
     [(10,32,2,2),(14,32,2,2),(13,12,4,4)], TEAL[3])
# strider: body 10x8x16, neck 4x12x4, head 6x5x7, leg 3x14x3
skin('strider', 9, [(0,0,10,8,16,SAND), (0,24,4,12,4,SAND), (16,24,6,5,7,STONE), (42,24,3,14,3,STONE)],
     [(16,31,1,2),(30,31,1,2)], rgb('1a0c08'))

names = {'block.amberreach.ringstone': 'Ringstone', 'block.amberreach.rune_ringstone': 'Rune Ringstone',
 'block.amberreach.amber_glass': 'Amber Glass', 'block.amberreach.sunshard_cluster': 'Sunshard Cluster',
 'block.amberreach.amber_sand': 'Amber Sand', 'block.amberreach.amber_urn': 'Amber Urn',
 'item.amberreach.ring_key': 'Ring Key', 'item.amberreach.sunshard': 'Sunshard', 'item.amberreach.halo_blade': 'Halo Blade',
 'item.amberreach.orbit_charm': 'Orbit Charm', 'item.amberreach.keeper_core': 'Keeper Core',
 'entity.amberreach.shardling': 'Shardling', 'entity.amberreach.keeper': 'Orrery Keeper', 'entity.amberreach.strider': 'Dune Strider'}
dump(f'{A}/lang/en_us.json', names)

# contact sheet for review
tiles = [Image.open(f'{A}/textures/{k}/{n}.png').convert('RGBA') for k, n in
         [('block', b) for b in all_blocks] + [('item', i) for i in items]]
sheet = Image.new('RGBA', (6 * 144, 2 * 144), (60, 60, 70, 255))
for i, t in enumerate(tiles):
    sheet.alpha_composite(t.resize((128, 128), Image.NEAREST), ((i % 6) * 144 + 8, (i // 6) * 144 + 8))
sheet.save('/tmp/sheet.png')
