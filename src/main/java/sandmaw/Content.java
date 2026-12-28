package sandmaw;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import sandmaw.entity.Corpse;
import sandmaw.entity.SandWorm;
import sandmaw.world.DuneBiomes;
import sandmaw.world.DuneGenerator;
import sandmaw.world.Temple;

public final class Content {
    private static final List<Item> ALL = new ArrayList<>();

    public static Block DUNE_SAND, EMBER_SAND, BONE_SAND, DUNE_STONE, TEMPLE_BRICK, TEMPLE_GLYPH, TEMPLE_LAMP,
            ALTAR, TARP, NECTAR_BLOCK, PALM_LOG, PALM_LEAVES, WORM_BONE;
    public static FlowingFluid NECTAR, FLOWING_NECTAR;
    public static Item NECTAR_BUCKET, HEART, COMPASS, BAIT, HARNESS, THUMPER, NETHERITE_THUMPER, SKIN, TOOTH,
            ELDER_TOOTH, TOOTH_SWORD, TOOTH_SPEAR, ELDER_SWORD, ELDER_SPEAR, DUNE_PAIL, EMBER_PAIL, SLATE_PAIL;
    public static EntityType<SandWorm> DUNE_WORM, EMBER_WORM, SLATE_WORM, GRANDFATHER;
    public static EntityType<Corpse> CORPSE;

    private static BlockBehaviour.Properties of(float strength, SoundType sound) {
        return BlockBehaviour.Properties.of().strength(strength, strength * 3).sound(sound);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        var key = ResourceKey.create(Registries.BLOCK, Sandmaw.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    private static Item item(String name, Function<Item.Properties, Item> factory) {
        var key = ResourceKey.create(Registries.ITEM, Sandmaw.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        ALL.add(item);
        return item;
    }

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Sandmaw.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    private static EntityType<SandWorm> worm(String name, SandWorm.Kind kind) {
        EntityType<SandWorm> type = entity(name, EntityType.Builder
                .<SandWorm>of((t, level) -> new SandWorm(t, level, kind), MobCategory.CREATURE)
                .sized(kind == SandWorm.Kind.GRANDFATHER ? 1.8f : 3f, kind == SandWorm.Kind.GRANDFATHER ? 2f : 2.8f).clientTrackingRange(12).fireImmune());
        FabricDefaultAttributeRegistry.register(type, SandWorm.attributes(kind));
        return type;
    }

    static void register() {
        DUNE_SAND = block("dune_sand", Block::new, of(0.5f, SoundType.SAND));
        EMBER_SAND = block("ember_sand", Block::new, of(0.5f, SoundType.SAND));
        BONE_SAND = block("bone_sand", Block::new, of(0.6f, SoundType.SAND));
        DUNE_STONE = block("dune_stone", Block::new, of(1.5f, SoundType.STONE));
        TEMPLE_BRICK = block("temple_brick", Block::new, of(3f, SoundType.DEEPSLATE_BRICKS));
        TEMPLE_GLYPH = block("temple_glyph", Block::new, of(3f, SoundType.DEEPSLATE_BRICKS).lightLevel(s -> 7));
        TEMPLE_LAMP = block("temple_lamp", Block::new, of(1f, SoundType.GLASS).lightLevel(s -> 15));
        ALTAR = block("rift_altar", Gear.Altar::new, BlockBehaviour.Properties.of().strength(-1f, 3600000f).lightLevel(s -> 12));
        TARP = block("worm_tarp", Gear.Tarp::new, of(0.8f, SoundType.WOOL).noOcclusion());
        PALM_LOG = block("palm_log", Block::new, of(2f, SoundType.WOOD));
        PALM_LEAVES = block("palm_leaves", Block::new, of(0.2f, SoundType.GRASS).noOcclusion());
        WORM_BONE = block("worm_bone", Block::new, of(2f, SoundType.BONE_BLOCK));

        NECTAR = Registry.register(BuiltInRegistries.FLUID, Sandmaw.id("nectar"), new Nectar.Still());
        FLOWING_NECTAR = Registry.register(BuiltInRegistries.FLUID, Sandmaw.id("flowing_nectar"), new Nectar.Flowing());
        var liquid = ResourceKey.create(Registries.BLOCK, Sandmaw.id("nectar"));
        NECTAR_BLOCK = Registry.register(BuiltInRegistries.BLOCK, liquid, new LiquidBlock(NECTAR, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_BLUE).replaceable().noCollision().strength(100f).noLootTable()
                .pushReaction(PushReaction.DESTROY).liquid().lightLevel(s -> 9).sound(SoundType.EMPTY).setId(liquid)) {});
        NECTAR_BUCKET = item("nectar_bucket", p -> new BucketItem(NECTAR, p.stacksTo(1).craftRemainder(Items.BUCKET)));

        HEART = item("dune_heart", p -> new Gear.Heart(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        COMPASS = item("tremor_compass", p -> new Gear.Compass(p.stacksTo(1)));
        BAIT = item("worm_bait", Item::new);
        HARNESS = item("worm_harness", p -> new Item(p.stacksTo(1)));
        THUMPER = item("thumper", p -> new Gear.Thumper(p.stacksTo(1)));
        NETHERITE_THUMPER = item("netherite_thumper",
                p -> new Gear.GrandThumper(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        SKIN = item("worm_skin", Item::new);
        TOOTH = item("worm_tooth", Item::new);
        ELDER_TOOTH = item("grandfather_tooth", p -> new Item(p.rarity(Rarity.EPIC).fireResistant()));

        ToolMaterial tooth = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 9f, 6f, 16, ItemTags.PLANKS);
        ToolMaterial elder = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 6000, 14f, 18f, 22, ItemTags.PLANKS);
        TOOTH_SWORD = item("tooth_sword", p -> new Item(p.sword(tooth, 3f, -2.2f).rarity(Rarity.RARE)));
        TOOTH_SPEAR = item("tooth_spear", p -> new Item(p.spear(tooth, 1.05f, 1.3f, 0.4f, 2.5f, 9f, 5.5f, 5.1f, 8.75f, 4.6f)
                .rarity(Rarity.RARE)));
        ELDER_SWORD = item("grandfather_blade", p -> new Gear.ElderBlade(p.sword(elder, 3f, -2f).rarity(Rarity.EPIC).fireResistant()));
        ELDER_SPEAR = item("grandfather_spear", p -> new Item(p.spear(elder, 1.15f, 2f, 0.3f, 3f, 8f, 6f, 5.1f, 10f, 4.6f)
                .rarity(Rarity.EPIC).fireResistant()));

        DUNE_PAIL = item("dune_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> DUNE_WORM));
        EMBER_PAIL = item("ember_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> EMBER_WORM));
        SLATE_PAIL = item("slate_wormling_pail", p -> new Gear.Pail(p.stacksTo(1), () -> SLATE_WORM));

        DUNE_WORM = worm("dune_worm", SandWorm.Kind.DUNE);
        EMBER_WORM = worm("ember_worm", SandWorm.Kind.EMBER);
        SLATE_WORM = worm("slate_worm", SandWorm.Kind.SLATE);
        GRANDFATHER = worm("grandfather_worm", SandWorm.Kind.GRANDFATHER);
        CORPSE = entity("worm_corpse", EntityType.Builder.<Corpse>of(Corpse::new, MobCategory.MISC)
                .sized(3f, 1.6f).clientTrackingRange(10).fireImmune());
        FabricDefaultAttributeRegistry.register(CORPSE, Corpse.attributes());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Sandmaw.id("all"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.sandmaw"))
                .icon(() -> new ItemStack(TOOTH))
                .displayItems((params, out) -> ALL.forEach(out::accept)).build());

        Registry.register(BuiltInRegistries.BIOME_SOURCE, Sandmaw.id("dunes"), DuneBiomes.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Sandmaw.id("dunes"), DuneGenerator.CODEC);
        Temple.register();
    }
}
