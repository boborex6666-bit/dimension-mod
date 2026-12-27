# SPOILERS - open only if the recording stalls

Coordinates are inside the dimension. Commands need cheats enabled.
Go in first: `/execute in amberreach:reach run tp @s 0.5 64 0.5 180 -12`

## What's there
- **The Great Ring** (landmark): centre 0 103 -96, straight ahead (north) of arrival.
  `/tp @s 0 66 -60`
- **The core**: glowing sphere in the middle of the ring.
- **The vault**: under the core, floor at y 64. Chest at 0 65 -96 with Ringwalker Boots
  (higher jump, much safer falls, a bit faster, unbreakable) and 3 golden apples.
  `/tp @s 0 65 -90`
- **Two Ring Wardens** (large husks): -8 65 -88 and 8 65 -88.
- **A camel**: 6 64 -12.
- **Smaller standing rings**: scattered all over, outside the arrival corridor.
- **Dunes**: everywhere away from the corridor.

## Force things manually
Boots:
```
/give @s minecraft:golden_boots[minecraft:item_name="Ringwalker Boots",minecraft:unbreakable={},minecraft:attribute_modifiers=[{type:"minecraft:jump_strength",amount:0.3,operation:"add_value",slot:"feet",id:"amberreach:jump"},{type:"minecraft:safe_fall_distance",amount:16,operation:"add_value",slot:"feet",id:"amberreach:fall"},{type:"minecraft:movement_speed",amount:0.02,operation:"add_value",slot:"feet",id:"amberreach:speed"}]]
```
Warden:
```
/summon minecraft:husk ~3 ~ ~ {PersistenceRequired:1b,CustomName:"Ring Warden",Health:30f,attributes:[{id:"minecraft:max_health",base:30},{id:"minecraft:scale",base:1.5}]}
```
Camel: `/summon minecraft:camel ~3 ~ ~`

Ring Key:
```
/give @s minecraft:clock[minecraft:custom_data={ring_key:true},minecraft:item_name="Ring Key"]
```
