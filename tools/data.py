#!/usr/bin/env python3
"""Writes models, recipes, loot, names and worldgen files. Run from the repo root."""
import json, os

A, D = 'src/main/resources/assets/sandmaw', 'src/main/resources/data'

def put(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1)

lang = {'itemGroup.sandmaw': 'Sandmaw'}
BLOCKS = ['dune_sand', 'ember_sand', 'bone_sand', 'dune_stone', 'temple_brick', 'temple_glyph', 'temple_lamp',
          'rift_altar', 'worm_tarp', 'palm_log', 'palm_leaves', 'worm_bone']
for b in BLOCKS:
    if b == 'worm_tarp':
        t = 'sandmaw:block/worm_tarp'
        put(f'{A}/models/block/{b}.json', {'parent': 'minecraft:block/thin_block', 'textures': {'t': t, 'particle': t},
            'elements': [{'from': [0, 0, 0], 'to': [16, 2, 16], 'faces': {f: {'texture': '#t'} for f in
                          ('up', 'down', 'north', 'south', 'east', 'west')}}]})
    else:
        put(f'{A}/models/block/{b}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'sandmaw:block/{b}'}})
    put(f'{A}/blockstates/{b}.json', {'variants': {'': {'model': f'sandmaw:block/{b}'}}})
    put(f'{A}/items/{b}.json', {'model': {'type': 'minecraft:model', 'model': f'sandmaw:block/{b}'}})
    if b != 'rift_altar':
        put(f'{D}/sandmaw/loot_table/blocks/{b}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1,
            'entries': [{'type': 'minecraft:item', 'name': f'sandmaw:{b}'}]}]})
    lang[f'block.sandmaw.{b}'] = b.replace('_', ' ').title()
lang['block.sandmaw.nectar'] = 'Azure Nectar'
put(f'{A}/blockstates/nectar.json', {'variants': {'': {'model': 'sandmaw:block/nectar'}}})
put(f'{A}/models/block/nectar.json', {'textures': {'particle': 'sandmaw:block/nectar_still'}})

HELD = {'tooth_sword', 'grandfather_blade', 'tooth_spear', 'grandfather_spear'}
for i in ['nectar_bucket', 'dune_heart', 'tremor_compass', 'worm_bait', 'worm_harness', 'thumper', 'netherite_thumper',
          'worm_skin', 'worm_tooth', 'grandfather_tooth', 'dune_wormling_pail', 'ember_wormling_pail',
          'slate_wormling_pail', *sorted(HELD)]:
    put(f'{A}/models/item/{i}.json', {'parent': 'minecraft:item/' + ('handheld' if i in HELD else 'generated'),
                                     'textures': {'layer0': f'sandmaw:item/{i}'}})
    put(f'{A}/items/{i}.json', {'model': {'type': 'minecraft:model', 'model': f'sandmaw:item/{i}'}})
    lang[f'item.sandmaw.{i}'] = i.replace('_', ' ').title()
lang['item.sandmaw.nectar_bucket'] = 'Azure Nectar Bucket'
for e in ['dune_worm', 'ember_worm', 'slate_worm', 'grandfather_worm', 'worm_corpse']:
    lang[f'entity.sandmaw.{e}'] = e.replace('_', ' ').title()
put(f'{A}/lang/en_us.json', lang)

def shaped(name, pattern, key, count=1, result=None):
    put(f'{D}/sandmaw/recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment',
        'pattern': pattern, 'key': key, 'result': {'id': result or f'sandmaw:{name}', 'count': count}})
M, S = 'minecraft:', 'sandmaw:'
shaped('thumper', ['III', ' I ', 'III'], {'I': M + 'iron_ingot'})
shaped('netherite_thumper', ['NNN', 'NTN', 'NNN'], {'N': M + 'netherite_ingot', 'T': S + 'thumper'})
shaped('worm_harness', ['LSL', 'SIS', 'I I'], {'L': M + 'leather', 'S': S + 'worm_skin', 'I': M + 'iron_ingot'})
shaped('worm_tarp', ['SSS'], {'S': S + 'worm_skin'}, 6)
shaped('tooth_sword', ['T', 'T', 'W'], {'T': S + 'worm_tooth', 'W': M + 'stick'})
shaped('tooth_spear', ['  T', ' W ', 'W  '], {'T': S + 'worm_tooth', 'W': M + 'stick'})
shaped('grandfather_blade', ['E', 'E', 'B'], {'E': S + 'grandfather_tooth', 'B': S + 'tooth_sword'})
shaped('grandfather_spear', ['  E', ' B ', 'E  '], {'E': S + 'grandfather_tooth', 'B': S + 'tooth_spear'})
shaped('tremor_compass', [' S ', 'SCS', ' S '], {'S': M + 'sand', 'C': M + 'compass'})
put(f'{D}/sandmaw/recipe/worm_bait.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
    'ingredients': [M + 'rotten_flesh', M + 'cactus', M + 'gold_nugget'], 'result': {'id': S + 'worm_bait', 'count': 2}})
put(f'{D}/sandmaw/recipe/palm_planks.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [S + 'palm_log'], 'result': {'id': M + 'jungle_planks', 'count': 4}})

def tag(path, values): put(f'{D}/{path}.json', {'replace': False, 'values': values})
tag('minecraft/tags/block/mineable/shovel', [S + b for b in ('dune_sand', 'ember_sand', 'bone_sand')])
tag('minecraft/tags/block/mineable/pickaxe', [S + b for b in ('dune_stone', 'temple_brick', 'temple_glyph', 'worm_bone')])
tag('minecraft/tags/block/mineable/axe', [S + 'palm_log'])
tag('minecraft/tags/fluid/water', [S + 'nectar', S + 'flowing_nectar'])
tag('minecraft/tags/item/swords', [S + 'tooth_sword', S + 'grandfather_blade'])
tag('minecraft/tags/item/spears', [S + 'tooth_spear', S + 'grandfather_spear'])

def biome(name, sky, fog, creatures, monsters):
    spawn = lambda lst: [{'type': M + n, 'weight': w, 'minCount': 1, 'maxCount': c} for n, w, c in lst]
    put(f'{D}/sandmaw/worldgen/biome/{name}.json', {'has_precipitation': False, 'temperature': 2.0, 'downfall': 0.0,
        'effects': {'water_color': '#1e96f0', 'grass_color': '#8fb850', 'foliage_color': '#4f9a3c'},
        'attributes': {'minecraft:visual/sky_color': sky, 'minecraft:visual/fog_color': fog},
        'spawners': {'creature': spawn(creatures), 'monster': spawn(monsters)}, 'spawn_costs': {},
        'carvers': [], 'features': []})
husk = [('husk', 20, 3), ('spider', 5, 1)]
biome('dune_sea', '#e8c48a', '#f0d6a4', [('rabbit', 4, 3)], husk)
biome('ember_wastes', '#d8805a', '#c8704c', [], husk)
biome('bone_flats', '#b8b4ac', '#cfc8b8', [], [('skeleton', 20, 3), ('husk', 10, 2)])
biome('oasis', '#7fc4f0', '#bfe4f4', [('camel', 4, 2), ('rabbit', 6, 3), ('chicken', 4, 3)], [])

put(f'{D}/sandmaw/dimension/dunes.json', {'type': 'minecraft:overworld', 'generator': {'type': 'sandmaw:dunes',
    'biome_source': {'type': 'sandmaw:dunes', 'biomes': [S + b for b in ('dune_sea', 'ember_wastes', 'bone_flats', 'oasis')]}}})

put(f'{D}/sandmaw/worldgen/structure/worm_temple.json', {'type': 'sandmaw:worm_temple', 'biomes': '#sandmaw:has_temple',
    'spawn_overrides': {}, 'step': 'surface_structures', 'terrain_adaptation': 'none'})
put(f'{D}/sandmaw/worldgen/structure_set/worm_temple.json', {'structures': [{'structure': S + 'worm_temple', 'weight': 1}],
    'placement': {'type': 'minecraft:random_spread', 'spacing': 40, 'separation': 16, 'salt': 8675309}})
tag('sandmaw/tags/worldgen/structure/temple', [S + 'worm_temple'])
tag('sandmaw/tags/worldgen/biome/has_temple', [M + b for b in ('desert', 'badlands', 'eroded_badlands', 'wooded_badlands',
    'savanna', 'savanna_plateau', 'plains', 'sunflower_plains')])
