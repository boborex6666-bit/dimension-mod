package sandmaw;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import sandmaw.entity.Corpse;
import sandmaw.entity.SandWorm;
import sandmaw.entity.WormPart;
import sandmaw.world.DuneBiomes;
import sandmaw.world.DuneGenerator;
import sandmaw.world.Temple;

public final class Content {
    private static final List<Item> ALL = new ArrayList<>();

    public static Block DUNE_SAND, EMBER_SAND, BONE_SAND, CRACKED_EARTH, DUNE_STONE, SMOOTH_DUNE_STONE, DUNE_BRICKS,
            CARVED_DUNE_STONE, DUNE_PILLAR, EMBER_STONE, EMBER_BRICKS, BONE_BRICKS, TEMPLE_BRICK, TEMPLE_GLYPH, TEMPLE_LAMP,
            ALTAR, TARP, TARP_POLE, LURE, NECTAR_BLOCK, PALM_LOG, PALM_PLANKS, PALM_LEAVES, WORM_BONE, HIDE_BLOCK,
            NECTAR_LANTERN, SAND_GLASS, DRY_SHRUB, DESERT_BLOOM, OASIS_REED, SPINE_CACTUS, BONE_SPIKE, NECTAR_CRYSTAL;
    public static FlowingFluid NECTAR, FLOWING_NECTAR;
    public static Item NECTAR_BUCKET, HEART, COMPASS, BAIT, HARNESS, WHISTLE, THUMPER, NETHERITE_THUMPER, SKIN, TOOTH,
            ELDER_TOOTH, TOOTH_SWORD, TOOTH_SPEAR, TOOTH_DAGGER, TOOTH_PICKAXE, TOOTH_AXE, TOOTH_SHOVEL, ELDER_SWORD,
            ELDER_SPEAR, HIDE_HELMET, HIDE_CHEST, HIDE_LEGS, HIDE_BOOTS, RAW_MEAT, COOKED_MEAT, DATES, NECTAR_FLASK,
            DUNE_PAIL, EMBER_PAIL, SLATE_PAIL, DUNE_EGG, EMBER_EGG, SLATE_EGG, GRANDFATHER_EGG;
    public static EntityType<SandWorm> DUNE_WORM, EMBER_WORM, SLATE_WORM, GRANDFATHER;
    public static EntityType<Corpse> CORPSE;
    public static EntityType<WormPart> PART;

    public static SoundEvent ROAR, GROWL, HURT, DEATH, BITE, DIVE, SLAM, RUMBLE, WARN, GASP;

    private static SoundEvent sound(String name) {
        var id = Sandmaw.id("worm." + name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private static BlockBehaviour.Properties of(float strength, SoundType sound) {
        return BlockBehaviour.Properties.of().strength(strength, strength * 3).sound(sound);
    }

    private static BlockBehaviour.Properties plant(SoundType sound) {
        return BlockBehaviour.Properties.of().instabreak().sound(sound).noCollision().noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        var key = ResourceKey.create(Registries.BLOCK, Sandmaw.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    private static Block cube(String name, float strength, SoundType sound) { return block(name, Block::new, of(strength, sound)); }

    private static void stairsAndSlab(String name, Block base) {
        block(name + "_stairs", p -> new StairBlock(base.defaultBlockState(), p) {}, BlockBehaviour.Properties.ofFullCopy(base));
        block(name + "_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(base));
    }

    private static Item item(String name, Function<Item.Properties, Item> factory) {
        var key = ResourceKey.create(Registries.ITEM, Sandmaw.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        ALL.add(item);
        return item;
    }

    private static Item plain(String name) { return item(name, Item::new); }

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Sandmaw.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    private static EntityType<SandWorm> worm(String name, SandWorm.Kind kind) {
        boolean boss = kind == SandWorm.Kind.GRANDFATHER;
        EntityType<SandWorm> type = entity(name, EntityType.Builder
                .<SandWorm>of((t, level) -> new SandWorm(t, level, kind), MobCategory.CREATURE)
                .sized(boss ? 1.8f : 3f, boss ? 2f : 2.8f).clientTrackingRange(12).fireImmune());
        FabricDefaultAttributeRegistry.register(type, SandWorm.attributes(kind));
        return type;
    }

    static void register() {
        ROAR = sound("roar");
        GROWL = sound("growl");
        HURT = sound("hurt");
        DEATH = sound("death");
        BITE = sound("bite");
        DIVE = sound("dive");
        SLAM = sound("slam");
        RUMBLE = sound("rumble");
        WARN = sound("warn");
        GASP = sound("gasp");
        DUNE_SAND = cube("dune_sand", 0.5f, SoundType.SAND);
        EMBER_SAND = cube("ember_sand", 0.5f, SoundType.SAND);
        BONE_SAND = cube("bone_sand", 0.6f, SoundType.SAND);
        CRACKED_EARTH = cube("cracked_earth", 0.8f, SoundType.GRAVEL);
        DUNE_STONE = cube("dune_stone", 1.5f, SoundType.STONE);
        SMOOTH_DUNE_STONE = cube("smooth_dune_stone", 1.5f, SoundType.STONE);
        DUNE_BRICKS = cube("dune_bricks", 2f, SoundType.STONE);
        stairsAndSlab("dune_brick", DUNE_BRICKS);
        block("dune_brick_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(DUNE_BRICKS));
        CARVED_DUNE_STONE = cube("carved_dune_stone", 2f, SoundType.STONE);
        DUNE_PILLAR = block("dune_pillar", RotatedPillarBlock::new, of(2f, SoundType.STONE));
        EMBER_STONE = cube("ember_stone", 1.5f, SoundType.STONE);
        EMBER_BRICKS = cube("ember_bricks", 2f, SoundType.STONE);
        stairsAndSlab("ember_brick", EMBER_BRICKS);
        WORM_BONE = block("worm_bone", RotatedPillarBlock::new, of(2f, SoundType.BONE_BLOCK));
        BONE_BRICKS = cube("bone_bricks", 2f, SoundType.BONE_BLOCK);
        stairsAndSlab("bone_brick", BONE_BRICKS);
        TEMPLE_BRICK = cube("temple_brick", 3f, SoundType.DEEPSLATE_BRICKS);
        TEMPLE_GLYPH = block("temple_glyph", Block::new, of(3f, SoundType.DEEPSLATE_BRICKS).lightLevel(s -> 7));
        TEMPLE_LAMP = block("temple_lamp", Block::new, of(1f, SoundType.GLASS).lightLevel(s -> 15));
        ALTAR = block("rift_altar", Gear.Altar::new, BlockBehaviour.Properties.of().strength(-1f, 3600000f).lightLevel(s -> 12));
        PALM_LOG = block("palm_log", RotatedPillarBlock::new, of(2f, SoundType.WOOD).ignitedByLava());
        PALM_PLANKS = cube("palm_planks", 2f, SoundType.WOOD);
        stairsAndSlab("palm", PALM_PLANKS);
        PALM_LEAVES = block("palm_leaves", Block::new, of(0.2f, SoundType.GRASS).noOcclusion());
        HIDE_BLOCK = cube("worm_hide_block", 1.2f, SoundType.WOOL);
        TARP = block("worm_tarp", Decor.Tarp::new, of(0.6f, SoundType.WOOL).noOcclusion().dynamicShape());
        TARP_POLE = block("tarp_pole", Decor.Pole::new, of(1f, SoundType.WOOD).noOcclusion());
        LURE = block("lure_thumper", Decor.Lure::new, of(1f, SoundType.METAL).noOcclusion());
        NECTAR_LANTERN = block("nectar_lantern", Block::new, of(0.5f, SoundType.GLASS).lightLevel(s -> 15));
        SAND_GLASS = block("sand_glass", TransparentBlock::new, of(0.3f, SoundType.GLASS).noOcclusion());
        DRY_SHRUB = block("dry_shrub", Decor.Plant::new, plant(SoundType.GRASS));
        DESERT_BLOOM = block("desert_bloom", Decor.Plant::new, plant(SoundType.GRASS));
        OASIS_REED = block("oasis_reed", Decor.Plant::new, plant(SoundType.GRASS));
        SPINE_CACTUS = block("spine_cactus", Decor.Plant::new, plant(SoundType.WOOL));
        BONE_SPIKE = block("bone_spike", Decor.Plant::new, plant(SoundType.BONE_BLOCK));
        NECTAR_CRYSTAL = block("nectar_crystal", Decor.Plant::new, plant(SoundType.AMETHYST).lightLevel(s -> 11));

        NECTAR = Registry.register(BuiltInRegistries.FLUID, Sandmaw.id("nectar"), new Nectar.Still());
        FLOWING_NECTAR = Registry.register(BuiltInRegistries.FLUID, Sandmaw.id("flowing_nectar"), new Nectar.Flowing());
        var liquid = ResourceKey.create(Registries.BLOCK, Sandmaw.id("nectar"));
        NECTAR_BLOCK = Registry.register(BuiltInRegistries.BLOCK, liquid, new LiquidBlock(NECTAR, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_BLUE).replaceable().noCollision().strength(100f).noLootTable()
                .pushReaction(PushReaction.DESTROY).liquid().lightLevel(s -> 9).sound(SoundType.EMPTY).setId(liquid)) {});
        NECTAR_BUCKET = item("nectar_bucket", p -> new BucketItem(NECTAR, p.stacksTo(1).craftRemainder(Items.BUCKET)));

        HEART = item("dune_heart", p -> new Gear.Heart(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        COMPASS = item("tremor_compass", p -> new Gear.Compass(p.stacksTo(1)));
        BAIT = plain("worm_bait");
        HARNESS = item("worm_harness", p -> new Item(p.stacksTo(1)));
        WHISTLE = item("worm_whistle", p -> new Gear.Whistle(p.stacksTo(1)));
        THUMPER = item("thumper", p -> new Gear.Thumper(p.stacksTo(1)));
        NETHERITE_THUMPER = item("netherite_thumper",
                p -> new Gear.GrandThumper(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        SKIN = plain("worm_skin");
        TOOTH = plain("worm_tooth");
        ELDER_TOOTH = item("grandfather_tooth", p -> new Item(p.rarity(Rarity.EPIC).fireResistant()));

        TagKey<Item> toothRepair = TagKey.create(Registries.ITEM, Sandmaw.id("tooth_repair"));
        TagKey<Item> hideRepair = TagKey.create(Registries.ITEM, Sandmaw.id("hide_repair"));
        ToolMaterial tooth = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 9f, 6f, 16, toothRepair);
        ToolMaterial elder = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 6000, 14f, 18f, 22, toothRepair);
        TOOTH_SWORD = item("tooth_sword", p -> new Item(p.sword(tooth, 3f, -2.2f).rarity(Rarity.RARE)));
        TOOTH_DAGGER = item("tooth_dagger", p -> new Item(p.sword(tooth, 0f, -1.2f).rarity(Rarity.RARE)));
        TOOTH_SPEAR = item("tooth_spear", p -> new Item(p.spear(tooth, 1.05f, 1.3f, 0.4f, 2.5f, 9f, 5.5f, 5.1f, 8.75f, 4.6f)
                .rarity(Rarity.RARE)));
        TOOTH_PICKAXE = item("tooth_pickaxe", p -> new Item(p.pickaxe(tooth, 1f, -2.8f).rarity(Rarity.RARE)));
        TOOTH_AXE = item("tooth_axe", p -> new AxeItem(tooth, 5f, -3f, p.rarity(Rarity.RARE)));
        TOOTH_SHOVEL = item("tooth_shovel", p -> new ShovelItem(tooth, 1.5f, -3f, p.rarity(Rarity.RARE)));
        ELDER_SWORD = item("grandfather_blade", p -> new Gear.ElderBlade(p.sword(elder, 3f, -2f).rarity(Rarity.EPIC).fireResistant()));
        ELDER_SPEAR = item("grandfather_spear", p -> new Item(p.spear(elder, 1.15f, 2f, 0.3f, 3f, 8f, 6f, 5.1f, 10f, 4.6f)
                .rarity(Rarity.EPIC).fireResistant()));

        ArmorMaterial hide = new ArmorMaterial(30, Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 7,
                ArmorType.LEGGINGS, 5, ArmorType.BOOTS, 3), 14, SoundEvents.ARMOR_EQUIP_LEATHER, 2f, 0f, hideRepair,
                ResourceKey.create(EquipmentAssets.ROOT_ID, Sandmaw.id("wormhide")));
        HIDE_HELMET = item("wormhide_hood", p -> new Item(p.humanoidArmor(hide, ArmorType.HELMET)));
        HIDE_CHEST = item("wormhide_coat", p -> new Item(p.humanoidArmor(hide, ArmorType.CHESTPLATE)));
        HIDE_LEGS = item("wormhide_leggings", p -> new Item(p.humanoidArmor(hide, ArmorType.LEGGINGS)));
        HIDE_BOOTS = item("wormhide_boots", p -> new Item(p.humanoidArmor(hide, ArmorType.BOOTS)));

        RAW_MEAT = item("raw_worm_meat", p -> new Item(p.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).build())));
        COOKED_MEAT = item("cooked_worm_meat", p -> new Item(p.food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.8f).build())));
        DATES = item("dates", p -> new Item(p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4f).build())));
        NECTAR_FLASK = item("nectar_flask", p -> new Item(p.stacksTo(16).usingConvertsTo(Items.GLASS_BOTTLE).food(
                new FoodProperties.Builder().alwaysEdible().build(),
                Consumables.defaultDrink().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
                        new MobEffectInstance(MobEffects.SPEED, 1200, 1), new MobEffectInstance(MobEffects.REGENERATION, 200, 1),
                        new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200)))).build())));

        DUNE_PAIL = item("dune_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> DUNE_WORM));
        EMBER_PAIL = item("ember_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> EMBER_WORM));
        SLATE_PAIL = item("slate_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> SLATE_WORM));
        DUNE_EGG = item("dune_worm_spawn_egg", p -> new Gear.Egg(p, () -> DUNE_WORM));
        EMBER_EGG = item("ember_worm_spawn_egg", p -> new Gear.Egg(p, () -> EMBER_WORM));
        SLATE_EGG = item("slate_worm_spawn_egg", p -> new Gear.Egg(p, () -> SLATE_WORM));
        GRANDFATHER_EGG = item("grandfather_worm_spawn_egg", p -> new Gear.Egg(p.rarity(Rarity.EPIC), () -> GRANDFATHER));

        DUNE_WORM = worm("dune_worm", SandWorm.Kind.DUNE);
        EMBER_WORM = worm("ember_worm", SandWorm.Kind.EMBER);
        SLATE_WORM = worm("slate_worm", SandWorm.Kind.SLATE);
        GRANDFATHER = worm("grandfather_worm", SandWorm.Kind.GRANDFATHER);
        CORPSE = entity("worm_corpse", EntityType.Builder.<Corpse>of(Corpse::new, MobCategory.MISC)
                .sized(3f, 1.6f).clientTrackingRange(10).fireImmune());
        FabricDefaultAttributeRegistry.register(CORPSE, Corpse.attributes());
        PART = entity("worm_part", EntityType.Builder.<WormPart>of(WormPart::new, MobCategory.MISC)
                .sized(1f, 1f).clientTrackingRange(12).updateInterval(10).fireImmune().noSave().noSummon());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Sandmaw.id("all"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.sandmaw"))
                .icon(() -> new ItemStack(DUNE_EGG))
                .displayItems((params, out) -> ALL.forEach(out::accept)).build());

        Registry.register(BuiltInRegistries.BIOME_SOURCE, Sandmaw.id("dunes"), DuneBiomes.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Sandmaw.id("dunes"), DuneGenerator.CODEC);
        Temple.register();
    }
}
