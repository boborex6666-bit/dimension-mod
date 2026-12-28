package amberreach;

import amberreach.entity.Keeper;
import amberreach.entity.Shardling;
import amberreach.entity.Strider;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class Content {
    public static Block RINGSTONE, RUNE, GLASS, SHARDS, SAND, URN;
    public static Item KEY, SHARD, BLADE, CHARM, CORE;
    public static EntityType<Shardling> SHARDLING;
    public static EntityType<Keeper> KEEPER;
    public static EntityType<Strider> STRIDER;

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("amberreach", path); }

    private static Block block(String name, BlockBehaviour.Properties props) {
        var key = ResourceKey.create(Registries.BLOCK, id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, new Block(props.setId(key)));
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    private static Item item(String name, Function<Item.Properties, Item> factory) {
        var key = ResourceKey.create(Registries.ITEM, id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> e.accept(item));
        return item;
    }

    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().strength(1.5f, 6f).sound(SoundType.STONE);
    }

    static void register() {
        RINGSTONE = block("ringstone", stone());
        RUNE = block("rune_ringstone", stone().lightLevel(s -> 12));
        GLASS = block("amber_glass", BlockBehaviour.Properties.of().strength(0.4f).sound(SoundType.GLASS)
                .noOcclusion().lightLevel(s -> 10));
        SHARDS = block("sunshard_cluster", stone().lightLevel(s -> 9).sound(SoundType.AMETHYST).noCollision().noOcclusion());
        SAND = block("amber_sand", BlockBehaviour.Properties.of().strength(0.5f).sound(SoundType.SAND));
        URN = block("amber_urn", stone().strength(0.6f));

        KEY = item("ring_key", p -> new Gadgets.Key(p.stacksTo(1).rarity(Rarity.UNCOMMON)));
        SHARD = item("sunshard", p -> new Item(p));
        BLADE = item("halo_blade", p -> new Gadgets.Blade(p.sword(ToolMaterial.DIAMOND, 3f, -2.2f).rarity(Rarity.RARE)));
        CHARM = item("orbit_charm", p -> new Gadgets.Charm(p.stacksTo(1).rarity(Rarity.EPIC)));
        CORE = item("keeper_core", p -> new Item(p.rarity(Rarity.RARE)));

        SHARDLING = entity("shardling", EntityType.Builder.of(Shardling::new, MobCategory.MONSTER).sized(0.8f, 0.9f));
        KEEPER = entity("keeper", EntityType.Builder.of(Keeper::new, MobCategory.MONSTER).sized(1.4f, 2.6f).fireImmune());
        STRIDER = entity("strider", EntityType.Builder.of(Strider::new, MobCategory.CREATURE).sized(1.1f, 1.8f));
        FabricDefaultAttributeRegistry.register(SHARDLING, Shardling.attributes());
        FabricDefaultAttributeRegistry.register(KEEPER, Keeper.attributes());
        FabricDefaultAttributeRegistry.register(STRIDER, Strider.attributes());
    }
}
