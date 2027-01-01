#!/usr/bin/env python3
"""Writes models, recipes, loot, names, tags and worldgen files. Run from the repo root."""
import json, os, shutil

A, D = 'src/main/resources/assets/sandmaw', 'src/main/resources/data'
M, S = 'minecraft:', 'sandmaw:'
for old in (f'{A}/blockstates', f'{A}/models', f'{A}/items', f'{A}/lang', f'{A}/equipment', D):
    shutil.rmtree(old, ignore_errors=True)


def put(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, separators=(',', ':'))


def nice(name):
    return name.replace('_', ' ').title()


lang = {'itemGroup.sandmaw': 'Sandmaw', 'block.sandmaw.nectar': 'Azure Nectar'}


def tex(name):
    return f'{S}block/{name}'


def model(name, parent=None, textures=None, **extra):
    obj = dict(extra)
    if parent:
        obj['parent'] = parent
    if textures:
        obj['textures'] = textures
    put(f'{A}/models/block/{name}.json', obj)
    return f'{S}block/{name}'


def item_of(name, model_id):
    put(f'{A}/items/{name}.json', {'model': {'type': M + 'model', 'model': model_id}})


def flat_item(name, texture, parent='generated'):
    put(f'{A}/models/item/{name}.json', {'parent': M + 'item/' + parent, 'textures': {'layer0': texture}})
    item_of(name, f'{S}item/{name}')


def drop(name, *extra_pools, functions=None):
    entry = {'type': M + 'item', 'name': S + name}
    if functions:
        entry['functions'] = functions
    put(f'{D}/sandmaw/loot_table/blocks/{name}.json',
        {'type': M + 'block', 'pools': [{'rolls': 1, 'entries': [entry]}, *extra_pools]})


def simple_state(name, model_id):
    put(f'{A}/blockstates/{name}.json', {'variants': {'': {'model': model_id}}})


def block(name, model_id, loot=True):
    """Blockstate with one look, the item that shows it, its name and its drop."""
    simple_state(name, model_id)
    item_of(name, model_id)
    named(name)
    if loot:
        drop(name)


def named(name):
    lang[f'block.sandmaw.{name}'] = nice(name)


# ---- plain cubes
for b in ['dune_sand', 'ember_sand', 'bone_sand', 'cracked_earth', 'dune_stone', 'smooth_dune_stone', 'dune_bricks',
          'carved_dune_stone', 'ember_stone', 'ember_bricks', 'bone_bricks', 'temple_brick', 'temple_glyph',
          'temple_lamp', 'palm_planks', 'worm_hide_block', 'nectar_lantern', 'sand_glass']:
    block(b, model(b, M + 'block/cube_all', {'all': tex(b)}))
block('palm_leaves', model('palm_leaves', M + 'block/cube_all', {'all': tex('palm_leaves')}), loot=False)
drop('palm_leaves', {'rolls': 1, 'conditions': [{'condition': M + 'random_chance', 'chance': 0.15}],
                     'entries': [{'type': M + 'item', 'name': S + 'dates'}]})
block('rift_altar', model('rift_altar', M + 'block/cube_bottom_top',
                          {'side': tex('rift_altar'), 'top': tex('rift_altar_top'), 'bottom': tex('rift_altar_top')}),
      loot=False)

# ---- logs and pillars
for b in ['dune_pillar', 'worm_bone', 'palm_log']:
    ends = {'end': tex(b + '_top'), 'side': tex(b)}
    up = model(b, M + 'block/cube_column', ends)
    side = model(b + '_horizontal', M + 'block/cube_column_horizontal', ends)
    put(f'{A}/blockstates/{b}.json', {'variants': {
        'axis=y': {'model': up}, 'axis=z': {'model': side, 'x': 90}, 'axis=x': {'model': side, 'x': 90, 'y': 90}}})
    item_of(b, up)
    named(b)
    drop(b)

# ---- plants
for b in ['dry_shrub', 'desert_bloom', 'oasis_reed', 'spine_cactus', 'bone_spike', 'nectar_crystal']:
    simple_state(b, model(b, M + 'block/cross', {'cross': tex(b)}))
    flat_item(b, tex(b))
    named(b)
    drop(b)

# ---- stairs, slabs, wall
YAW = {'east': 0, 'south': 90, 'west': 180, 'north': 270}


def stairs(name, base):
    t = {k: tex(base) for k in ('bottom', 'top', 'side')}
    straight = model(name, M + 'block/stairs', t)
    inner = model(name + '_inner', M + 'block/inner_stairs', t)
    outer = model(name + '_outer', M + 'block/outer_stairs', t)
    variants = {}
    for facing, yaw in YAW.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                v = {'model': straight if shape == 'straight' else inner if shape.startswith('inner') else outer}
                y = yaw
                if half == 'bottom' and shape.endswith('left'):
                    y -= 90
                if half == 'top':
                    v['x'] = 180
                    if shape.endswith('right'):
                        y += 90
                if y % 360:
                    v['y'] = y % 360
                if 'x' in v or 'y' in v:
                    v['uvlock'] = True
                variants[f'facing={facing},half={half},shape={shape}'] = v
    put(f'{A}/blockstates/{name}.json', {'variants': variants})
    item_of(name, straight)
    named(name)
    drop(name)


def slab(name, base):
    t = {k: tex(base) for k in ('bottom', 'top', 'side')}
    low = model(name, M + 'block/slab', t)
    high = model(name + '_top', M + 'block/slab_top', t)
    put(f'{A}/blockstates/{name}.json', {'variants': {
        'type=bottom': {'model': low}, 'type=top': {'model': high}, 'type=double': {'model': f'{S}block/{base}'}}})
    item_of(name, low)
    named(name)
    drop(name, functions=[{'function': M + 'set_count', 'count': 2, 'add': False, 'conditions': [
        {'condition': M + 'block_state_property', 'block': S + name, 'properties': {'type': 'double'}}]}])


for prefix, base in [('dune_brick', 'dune_bricks'), ('ember_brick', 'ember_bricks'),
                     ('bone_brick', 'bone_bricks'), ('palm', 'palm_planks')]:
    stairs(prefix + '_stairs', base)
    slab(prefix + '_slab', base)

w = {'wall': tex('dune_bricks')}
post = model('dune_brick_wall_post', M + 'block/template_wall_post', w)
low = model('dune_brick_wall_side', M + 'block/template_wall_side', w)
tall = model('dune_brick_wall_side_tall', M + 'block/template_wall_side_tall', w)
parts = [{'when': {'up': 'true'}, 'apply': {'model': post}}]
for facing, y in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
    for height, m in [('low', low), ('tall', tall)]:
        apply = {'model': m, 'uvlock': True}
        if y:
            apply['y'] = y
        parts.append({'when': {facing: height}, 'apply': apply})
put(f'{A}/blockstates/dune_brick_wall.json', {'multipart': parts})
item_of('dune_brick_wall', model('dune_brick_wall_inventory', M + 'block/wall_inventory', w))
named('dune_brick_wall')
drop('dune_brick_wall')


# ---- tarp: one model for every combination of corner heights
def plate(a, b, t='#t'):
    return {'from': a, 'to': b, 'faces': {f: {'texture': t} for f in ('up', 'down', 'north', 'south', 'east', 'west')}}


cloth = {'t': tex('worm_tarp'), 'particle': tex('worm_tarp')}
floor = model('worm_tarp', M + 'block/thin_block', cloth, elements=[plate([0, 0, 0], [16, 1, 16])])
variants = {'bottom=true': {'model': floor}}
for nw in range(4):
    for ne in range(4):
        for sw in range(4):
            for se in range(4):
                h = [14 - 3.5 * level for level in (nw, ne, sw, se)]
                elements = []
                for i in range(4):
                    for j in range(4):
                        u, v = (i + 0.5) / 4, (j + 0.5) / 4
                        y = h[0] * (1 - u) * (1 - v) + h[1] * u * (1 - v) + h[2] * (1 - u) * v + h[3] * u * v
                        y = round(y, 2)
                        elements.append(plate([i * 4, round(max(0, y - 1.5), 2), j * 4], [i * 4 + 4, y, j * 4 + 4]))
                m = model(f'tarp/{nw}{ne}{sw}{se}', M + 'block/thin_block', cloth, elements=elements,
                          ambientocclusion=False)
                variants[f'bottom=false,ne={ne},nw={nw},se={se},sw={sw}'] = {'model': m}
put(f'{A}/blockstates/worm_tarp.json', {'variants': variants})
item_of('worm_tarp', floor)
named('worm_tarp')
drop('worm_tarp')

post = {'t': tex('tarp_pole'), 'c': tex('worm_tarp'), 'particle': tex('tarp_pole')}
block('tarp_pole', model('tarp_pole', M + 'block/block', post, elements=[plate([6, 0, 6], [10, 16, 10])]))
model('tarp_pole_cloth', M + 'block/block', post,
      elements=[plate([6, 0, 6], [10, 16, 10]), plate([0, 12.5, 0], [16, 14, 16], '#c')])
put(f'{A}/blockstates/tarp_pole.json', {'variants': {
    'cloth=false': {'model': S + 'block/tarp_pole'}, 'cloth=true': {'model': S + 'block/tarp_pole_cloth'}}})
block('lure_thumper', model('lure_thumper', M + 'block/block',
                            {'t': tex('lure_thumper'), 'particle': tex('lure_thumper')},
                            elements=[plate([3, 0, 3], [13, 2, 13]), plate([6, 2, 6], [10, 9, 10]),
                                      plate([4, 9, 4], [12, 12, 12])]))

simple_state('nectar', f'{S}block/nectar')
model('nectar', textures={'particle': tex('nectar_still')})

# ---- items
HELD = {'tooth_sword', 'tooth_dagger', 'tooth_spear', 'tooth_pickaxe', 'tooth_axe', 'tooth_shovel',
        'grandfather_blade', 'grandfather_spear'}
ITEMS = ['nectar_bucket', 'dune_heart', 'tremor_compass', 'worm_bait', 'worm_harness', 'worm_whistle', 'thumper',
         'netherite_thumper', 'worm_skin', 'worm_tooth', 'grandfather_tooth', 'wormhide_hood', 'wormhide_coat',
         'wormhide_leggings', 'wormhide_boots', 'raw_worm_meat', 'cooked_worm_meat', 'dates', 'nectar_flask',
         'dune_wormling_pail', 'ember_wormling_pail', 'slate_wormling_pail', 'dune_worm_spawn_egg',
         'ember_worm_spawn_egg', 'slate_worm_spawn_egg', 'grandfather_worm_spawn_egg', *sorted(HELD)]
for i in ITEMS:
    flat_item(i, f'{S}item/{i}', 'handheld' if i in HELD else 'generated')
    lang[f'item.sandmaw.{i}'] = nice(i)
lang['item.sandmaw.nectar_bucket'] = 'Azure Nectar Bucket'
for e in ['dune_worm', 'ember_worm', 'slate_worm', 'grandfather_worm', 'worm_corpse', 'worm_part']:
    lang[f'entity.sandmaw.{e}'] = nice(e)
PAGES = [
    "SANDMAW\nField Guide\n\nGiant worms rule the Dunes. These pages tell you how to get there, survive, and make a worm your own.",
    "GETTING THERE\n\nPut 4 sand around a compass for a Tremor Compass. It finds a Worm Temple. Use the altar inside for the Dune Heart, which takes you there and back.",
    "THE WORMS\n\nDune: common.\nEmber: fast.\nSlate: tough.\n\nThey sense you from far off. A full Wormhide armour set hides you.",
    "FIGHTING\n\nA ring of jumping sand: a worm is about to burst up. Run.\n\nA winded worm stops and takes double damage.\n\nCut up its body for loot.",
    "TAMING\n\nBait: rotten flesh, cactus, gold nugget.\n\nWound a worm until it lies down, then give it bait. A wild baby takes it at once.",
    "RIDING\n\nUse a Harness on your worm, then use the worm.\n\nMove: steer\nJump: leap\nR or sprint: dive and surface\nSneak: get off",
    "HARNESS\n\nTop: leather, skin, leather\nMiddle: skin, iron, skin\nBottom: iron, gap, iron",
    "CALLING\n\n7 iron in an I shape make a Thumper. Use it in the Dunes to call a tamed worm.\n\nSneak-use your worm to make it wait or follow.",
    "BREEDING\n\nGive blue oasis nectar, in a bucket, to two grown worms of yours.\n\nFive bait grow the baby. While small, an empty bucket carries it home.",
    "TARPS\n\n3 skin make cloth, 3 sticks make posts. Use cloth on a post to hang it. Use cloth on cloth to roll out more, the way you face. It reaches 6 blocks.",
    "THE GRANDFATHER\n\n8 netherite ingots around a Thumper. Use it in the Dunes, and be ready. His teeth make the finest weapons.",
    "Lost this book?\n\nCraft a book with sand to write it again.",
]
for n, page in enumerate(PAGES):
    lang[f'book.sandmaw.{n}'] = page
lang['key.sandmaw.burrow'] = 'Worm: Dive / Surface'
for name, text in {'roar': 'Sand worm roars', 'growl': 'Sand worm growls', 'hurt': 'Sand worm screeches',
                   'death': 'Sand worm dies', 'bite': 'Sand worm bites', 'dive': 'Sand worm dives',
                   'slam': 'Sand worm crashes down', 'rumble': 'Something moves under the sand',
                   'warn': 'The sand heaves', 'gasp': 'Sand worm gasps'}.items():
    lang[f'subtitles.sandmaw.worm.{name}'] = text


def advancement(name, parent, icon, title, description, criterion=None, frame='task', quiet=False):
    """No criterion means the mod's own code grants it."""
    display = {'icon': {'id': S + icon}, 'title': {'translate': f'advancement.sandmaw.{name}'},
               'description': {'translate': f'advancement.sandmaw.{name}.desc'}, 'frame': frame}
    obj = {'display': display, 'criteria': {'done': criterion or {'trigger': M + 'impossible'}}}
    if parent:
        obj['parent'] = S + parent
    else:
        display['background'] = S + 'block/dune_bricks'
    if quiet:
        display['show_toast'] = display['announce_to_chat'] = False
    lang[f'advancement.sandmaw.{name}'] = title
    lang[f'advancement.sandmaw.{name}.desc'] = description
    put(f'{D}/sandmaw/advancement/{name}.json', obj)


def has(*items):
    return {'trigger': M + 'inventory_changed', 'conditions': {'items': [{'items': S + i} for i in items]}}


advancement('root', None, 'dune_worm_spawn_egg', 'Sandmaw', 'Something vast is moving under the sand',
            {'trigger': M + 'tick'}, quiet=True)
advancement('compass', 'root', 'tremor_compass', 'Follow the Tremors', 'Craft a Tremor Compass', has('tremor_compass'))
advancement('dunes', 'compass', 'dune_heart', 'A World of Sand', 'Reach the Dunes',
            {'trigger': M + 'changed_dimension', 'conditions': {'to': S + 'dunes'}})
advancement('strike', 'dunes', 'tooth_sword', 'While It Gasps', 'Hit a winded worm')
advancement('harvest', 'strike', 'worm_skin', 'Nothing Wasted', 'Cut skin from a fallen worm', has('worm_skin'))
advancement('armour', 'harvest', 'wormhide_hood', 'One With the Sand', 'Gather a full set of Wormhide armour',
            has('wormhide_hood', 'wormhide_coat', 'wormhide_leggings', 'wormhide_boots'), frame='goal')
advancement('shade', 'harvest', 'worm_tarp', 'Shade at Last', 'Craft a Worm Tarp', has('worm_tarp'))
advancement('tame', 'dunes', 'worm_bait', 'Desert Friend', 'Tame a sand worm', frame='goal')
advancement('ride', 'tame', 'worm_harness', 'Worm Rider', 'Ride a sand worm', frame='goal')
advancement('thumper', 'tame', 'thumper', 'Calling', 'Craft a Thumper', has('thumper'))
advancement('breed', 'tame', 'nectar_bucket', 'A New Generation', 'Breed two of your worms')
advancement('grow', 'breed', 'dune_wormling_pail', 'All Grown Up', 'Raise a baby worm to full size')
advancement('wake', 'thumper', 'netherite_thumper', 'Wake the Old One', 'Craft a Netherite Thumper',
            has('netherite_thumper'), frame='goal')
advancement('grandfather', 'wake', 'grandfather_tooth', 'Grandfather Falls', 'Take a tooth from the Grandfather Worm',
            has('grandfather_tooth'), frame='challenge')
put(f'{A}/lang/en_us.json', lang)
put(f'{A}/equipment/wormhide.json', {'layers': {k: [{'texture': S + 'wormhide'}]
                                                for k in ('humanoid', 'humanoid_leggings')}})


# ---- recipes
def recipe(name, obj):
    put(f'{D}/sandmaw/recipe/{name}.json', obj)


def result(name, count):
    return {'id': name if ':' in name else S + name, 'count': count}


def full(name):
    return name if ':' in name else S + name


def shaped(name, pattern, key, count=1, category='equipment'):
    recipe(name, {'type': M + 'crafting_shaped', 'category': category, 'pattern': pattern,
                  'key': {k: full(v) for k, v in key.items()}, 'result': result(name, count)})


def shapeless(name, ingredients, count=1, category='misc'):
    recipe(name, {'type': M + 'crafting_shapeless', 'category': category,
                  'ingredients': [full(i) for i in ingredients], 'result': result(name, count)})


def cooked(name, source, output, kind, time, xp, category):
    recipe(name, {'type': M + kind, 'category': category, 'ingredient': full(source),
                  'result': {'id': full(output)}, 'experience': xp, 'cookingtime': time})


recipe('guide', {'type': M + 'crafting_shapeless', 'category': 'misc', 'ingredients': [M + 'book', M + 'sand'],
                 'result': {'id': M + 'written_book', 'count': 1, 'components': {M + 'written_book_content': {
                     'title': 'Sandmaw Guide', 'author': 'A dune wanderer', 'resolved': True,
                     'pages': [{'translate': f'book.sandmaw.{n}'} for n in range(len(PAGES))]}}}})
iron, stick = M + 'iron_ingot', M + 'stick'
shaped('thumper', ['III', ' I ', 'III'], {'I': iron})
shaped('netherite_thumper', ['NNN', 'NTN', 'NNN'], {'N': M + 'netherite_ingot', 'T': 'thumper'})
shaped('worm_harness', ['LSL', 'SIS', 'I I'], {'L': M + 'leather', 'S': 'worm_skin', 'I': iron})
shaped('worm_tarp', ['SSS'], {'S': 'worm_skin'}, 6)
shaped('tooth_sword', ['T', 'T', 'W'], {'T': 'worm_tooth', 'W': stick})
shaped('tooth_dagger', ['T', 'W'], {'T': 'worm_tooth', 'W': stick})
shaped('tooth_spear', ['  T', ' W ', 'W  '], {'T': 'worm_tooth', 'W': stick})
shaped('tooth_pickaxe', ['TTT', ' W ', ' W '], {'T': 'worm_tooth', 'W': stick})
shaped('tooth_axe', ['TT', 'TW', ' W'], {'T': 'worm_tooth', 'W': stick})
shaped('tooth_shovel', ['T', 'W', 'W'], {'T': 'worm_tooth', 'W': stick})
shaped('grandfather_blade', ['E', 'E', 'B'], {'E': 'grandfather_tooth', 'B': 'tooth_sword'})
shaped('grandfather_spear', ['  E', ' B ', 'E  '], {'E': 'grandfather_tooth', 'B': 'tooth_spear'})
shaped('wormhide_hood', ['SSS', 'S S'], {'S': 'worm_skin'})
shaped('wormhide_coat', ['S S', 'SSS', 'SSS'], {'S': 'worm_skin'})
shaped('wormhide_leggings', ['SSS', 'S S', 'S S'], {'S': 'worm_skin'})
shaped('wormhide_boots', ['S S', 'S S'], {'S': 'worm_skin'})
shaped('tremor_compass', [' S ', 'SCS', ' S '], {'S': M + 'sand', 'C': M + 'compass'})
shapeless('worm_bait', [M + 'rotten_flesh', M + 'cactus', M + 'gold_nugget'], 2)
shapeless('worm_whistle', ['worm_tooth', M + 'string', M + 'gold_nugget'])
shapeless('nectar_flask', ['nectar_bucket', M + 'glass_bottle', M + 'glass_bottle', M + 'glass_bottle'], 3, 'misc')

B = 'building'
shaped('dune_stone', ['XX', 'XX'], {'X': 'dune_sand'}, category=B)
cooked('smooth_dune_stone', 'dune_stone', 'smooth_dune_stone', 'smelting', 200, 0.1, 'blocks')
shaped('dune_bricks', ['XX', 'XX'], {'X': 'dune_stone'}, 4, B)
shaped('carved_dune_stone', ['X', 'X'], {'X': 'dune_brick_slab'}, category=B)
shaped('dune_pillar', ['X', 'X'], {'X': 'dune_bricks'}, 2, B)
shaped('dune_brick_wall', ['XXX', 'XXX'], {'X': 'dune_bricks'}, 6, B)
shaped('ember_stone', ['XX', 'XX'], {'X': 'ember_sand'}, category=B)
shaped('ember_bricks', ['XX', 'XX'], {'X': 'ember_stone'}, 4, B)
shaped('bone_bricks', ['XX', 'XX'], {'X': 'worm_bone'}, 4, B)
shapeless('palm_planks', ['palm_log'], 4, B)
for prefix, base in [('dune_brick', 'dune_bricks'), ('ember_brick', 'ember_bricks'),
                     ('bone_brick', 'bone_bricks'), ('palm', 'palm_planks')]:
    shaped(prefix + '_stairs', ['X  ', 'XX ', 'XXX'], {'X': base}, 4, B)
    shaped(prefix + '_slab', ['XXX'], {'X': base}, 6, B)
shaped('worm_hide_block', ['SS', 'SS'], {'S': 'worm_skin'}, category=B)
shaped('tarp_pole', ['W', 'W', 'W'], {'W': stick}, 4, B)
shaped('lure_thumper', [' T ', ' I ', 'III'], {'T': 'worm_skin', 'I': iron})
shaped('nectar_lantern', [' I ', 'ICI', ' I '], {'I': iron, 'C': 'nectar_crystal'}, category=B)
cooked('sand_glass', 'dune_sand', 'sand_glass', 'smelting', 200, 0.1, 'blocks')
cooked('cooked_worm_meat', 'raw_worm_meat', 'cooked_worm_meat', 'smelting', 200, 0.35, 'food')
cooked('cooked_worm_meat_campfire', 'raw_worm_meat', 'cooked_worm_meat', 'campfire_cooking', 600, 0.35, 'food')


# ---- tags
def tag(path, values):
    put(f'{D}/{path}.json', {'replace': False, 'values': values})


def ids(*names):
    return [S + n for n in names]


STAIRS = ['dune_brick_stairs', 'ember_brick_stairs', 'bone_brick_stairs', 'palm_stairs']
SLABS = ['dune_brick_slab', 'ember_brick_slab', 'bone_brick_slab', 'palm_slab']
tag('minecraft/tags/block/mineable/shovel', ids('dune_sand', 'ember_sand', 'bone_sand', 'cracked_earth'))
tag('minecraft/tags/block/mineable/pickaxe', ids(
    'dune_stone', 'smooth_dune_stone', 'dune_bricks', 'carved_dune_stone', 'dune_pillar', 'dune_brick_wall',
    'ember_stone', 'ember_bricks', 'bone_bricks', 'worm_bone', 'temple_brick', 'temple_glyph', 'lure_thumper',
    'dune_brick_stairs', 'dune_brick_slab', 'ember_brick_stairs', 'ember_brick_slab', 'bone_brick_stairs',
    'bone_brick_slab'))
tag('minecraft/tags/block/mineable/axe', ids('palm_log', 'palm_planks', 'palm_stairs', 'palm_slab', 'tarp_pole'))
for kind in ('block', 'item'):
    tag(f'minecraft/tags/{kind}/walls', ids('dune_brick_wall'))
    tag(f'minecraft/tags/{kind}/stairs', ids(*STAIRS))
    tag(f'minecraft/tags/{kind}/slabs', ids(*SLABS))
    tag(f'minecraft/tags/{kind}/planks', ids('palm_planks'))
    tag(f'minecraft/tags/{kind}/logs', ids('palm_log'))
tag('minecraft/tags/fluid/water', ids('nectar', 'flowing_nectar'))
tag('minecraft/tags/item/swords', ids('tooth_sword', 'tooth_dagger', 'grandfather_blade'))
tag('minecraft/tags/item/spears', ids('tooth_spear', 'grandfather_spear'))
tag('minecraft/tags/item/pickaxes', ids('tooth_pickaxe'))
tag('minecraft/tags/item/axes', ids('tooth_axe'))
tag('minecraft/tags/item/shovels', ids('tooth_shovel'))
tag('minecraft/tags/item/head_armor', ids('wormhide_hood'))
tag('minecraft/tags/item/chest_armor', ids('wormhide_coat'))
tag('minecraft/tags/item/leg_armor', ids('wormhide_leggings'))
tag('minecraft/tags/item/foot_armor', ids('wormhide_boots'))
tag('sandmaw/tags/item/tooth_repair', ids('worm_tooth'))
tag('sandmaw/tags/item/hide_repair', ids('worm_skin'))


# ---- the dimension
def biome(name, sky, fog, water, creatures, monsters, dust=None, chance=0.0):
    spawn = lambda lst: [{'type': M + n, 'weight': wt, 'minCount': 1, 'maxCount': c} for n, wt, c in lst]
    attributes = {M + 'visual/sky_color': sky, M + 'visual/fog_color': fog}
    if dust:
        attributes[M + 'visual/ambient_particles'] = [{'particle': {'type': M + dust}, 'probability': chance}]
    put(f'{D}/sandmaw/worldgen/biome/{name}.json', {
        'has_precipitation': False, 'temperature': 2.0, 'downfall': 0.0,
        'effects': {'water_color': water, 'grass_color': '#8fb850', 'foliage_color': '#4f9a3c'},
        'attributes': attributes, 'spawners': {'creature': spawn(creatures), 'monster': spawn(monsters)},
        'spawn_costs': {}, 'carvers': [], 'features': []})


husk = [('husk', 20, 3), ('spider', 5, 1)]
biome('dune_sea', '#f2c98a', '#f5d9a8', '#1e96f0', [('rabbit', 4, 3)], husk, 'white_ash', 0.004)
biome('ember_wastes', '#e07a55', '#c9603f', '#1e96f0', [], husk, 'ash', 0.012)
biome('bone_flats', '#a9a6b8', '#d4cfc0', '#4a8fb0', [], [('skeleton', 20, 3), ('husk', 10, 2)], 'white_ash', 0.015)
biome('oasis', '#6ec1f5', '#c8ecf6', '#22c8e8', [('camel', 4, 2), ('rabbit', 6, 3), ('chicken', 4, 3)], [])

put(f'{D}/sandmaw/dimension/dunes.json', {'type': M + 'overworld', 'generator': {'type': S + 'dunes',
    'biome_source': {'type': S + 'dunes', 'biomes': ids('dune_sea', 'ember_wastes', 'bone_flats', 'oasis')}}})
put(f'{D}/sandmaw/worldgen/structure/worm_temple.json', {'type': S + 'worm_temple', 'biomes': '#sandmaw:has_temple',
    'spawn_overrides': {}, 'step': 'surface_structures', 'terrain_adaptation': 'none'})
put(f'{D}/sandmaw/worldgen/structure_set/worm_temple.json', {
    'structures': [{'structure': S + 'worm_temple', 'weight': 1}],
    'placement': {'type': M + 'random_spread', 'spacing': 40, 'separation': 16, 'salt': 8675309}})
tag('sandmaw/tags/worldgen/structure/temple', ids('worm_temple'))
tag('sandmaw/tags/worldgen/biome/has_temple', [M + b for b in (
    'desert', 'badlands', 'eroded_badlands', 'wooded_badlands', 'savanna', 'savanna_plateau', 'plains',
    'sunflower_plains')])
