package sandmaw;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.BlockHitResult;
import sandmaw.entity.SandWorm;

public final class Gear {
    /** Carries you to the dunes and back. Never wears out. */
    public static final class Heart extends Item {
        Heart(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) {
                travel(p);
                p.getCooldowns().addCooldown(p.getItemInHand(hand), 60);
            }
            return InteractionResult.SUCCESS;
        }
    }

    static void travel(ServerPlayer p) {
        ServerLevel from = (ServerLevel) p.level();
        var server = from.getServer();
        p.stopRiding();
        if (Sandmaw.inDunes(from)) {
            WormBook.Spot home = WormBook.home(server, p);
            teleport(p, home.level(), home.x(), home.y(), home.z());
        } else {
            ServerLevel dunes = server.getLevel(Sandmaw.DUNES);
            if (dunes == null) return;
            WormBook.setHome(server, p);
            int x = (int) Math.floor(p.getX()), z = (int) Math.floor(p.getZ());
            dunes.getChunk(x >> 4, z >> 4);
            int y = dunes.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            teleport(p, dunes, x + 0.5, y + 1, z + 0.5);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.5f, 1.2f);
    }

    private static void teleport(ServerPlayer p, ServerLevel to, double x, double y, double z) {
        p.teleportTo(to, x, y, z, Set.<Relative>of(), p.getYRot(), p.getXRot(), true);
    }

    /** Sits at the centre of the temple and hands out the Dune Heart. */
    public static final class Altar extends Block {
        public Altar(Properties p) { super(p); }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (p.getInventory().contains(new ItemStack(Content.HEART))) {
                p.displayClientMessage(Component.literal("You already carry a Dune Heart."), true);
            } else {
                p.getInventory().placeItemBackInInventory(new ItemStack(Content.HEART));
                level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.8f);
                p.displayClientMessage(Component.literal("The altar gives you the Dune Heart."), true);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class Compass extends Item {
        Compass(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer p) {
                TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, Sandmaw.id("temple"));
                BlockPos at = server.findNearestMapStructure(tag, p.blockPosition(), 100, false);
                p.sendSystemMessage(Component.literal(at == null ? "The needle finds no temple here. Try the Overworld."
                        : "A Worm Temple lies near x " + at.getX() + ", z " + at.getZ() + "."));
                p.getCooldowns().addCooldown(p.getItemInHand(hand), 100);
            }
            return InteractionResult.SUCCESS;
        }
    }

    private static boolean dunesOnly(Player player) {
        if (Sandmaw.inDunes(player.level())) return true;
        player.displayClientMessage(Component.literal("Nothing answers. Worms only hear this in the Dunes."), true);
        return false;
    }

    private static void thump(Level level, Player player) {
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, 3f, 0.5f);
        ((ServerLevel) level).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.1,
                player.getZ(), 30, 1.5, 0.1, 1.5, 0.01);
    }

    /** Opens a list of your tamed worms; click one to call it. */
    public static final class Thumper extends Item {
        Thumper(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer p) || !dunesOnly(p)) return InteractionResult.SUCCESS;
            List<WormBook.Entry> mine = WormBook.owned(((ServerLevel) level).getServer(), p);
            if (mine.isEmpty()) {
                p.displayClientMessage(Component.literal("You have no tamed worms yet."), true);
            } else {
                p.openMenu(new SimpleMenuProvider((id, inv, who) -> WormMenu.create(id, inv, mine),
                        Component.literal("Call a worm")));
            }
            return InteractionResult.SUCCESS;
        }

        static void call(ServerPlayer p, WormBook.Entry entry) {
            ServerLevel level = (ServerLevel) p.level();
            if (!Sandmaw.inDunes(level)) return;
            thump(level, p);
            double a = Math.toRadians(p.getYRot());
            WormBook.summon(level, entry, p.getX() - Math.sin(a) * 10, p.getY() + 0.5, p.getZ() + Math.cos(a) * 10);
        }
    }

    public static final class GrandThumper extends Item {
        GrandThumper(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer p) || !dunesOnly(p)) return InteractionResult.SUCCESS;
            ServerLevel server = (ServerLevel) level;
            if (!server.getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(200), SandWorm::isBoss).isEmpty()) {
                p.displayClientMessage(Component.literal("He is already here."), true);
                return InteractionResult.SUCCESS;
            }
            thump(level, p);
            double a = Math.toRadians(p.getYRot());
            int x = (int) (p.getX() - Math.sin(a) * 40), z = (int) (p.getZ() + Math.cos(a) * 40);
            int y = server.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Content.GRANDFATHER.spawn(server, new BlockPos(x, y, z), EntitySpawnReason.EVENT);
            server.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 8f, 0.5f);
            for (ServerPlayer other : server.players())
                other.sendSystemMessage(Component.literal("The ground splits. The Grandfather Worm has woken."));
            p.getCooldowns().addCooldown(p.getItemInHand(hand), 1200);
            return InteractionResult.SUCCESS;
        }
    }

    /** A tamed baby worm, carried. The only way a worm leaves the dunes. */
    public static final class Pail extends Item {
        private final Supplier<EntityType<SandWorm>> type;
        Pail(Properties p, Supplier<EntityType<SandWorm>> type) { super(p); this.type = type; }
        @Override public InteractionResult useOn(UseOnContext context) {
            if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer p) {
                BlockPos at = context.getClickedPos().relative(context.getClickedFace());
                SandWorm worm = type.get().spawn(level, at, EntitySpawnReason.BUCKET);
                if (worm == null) return InteractionResult.FAIL;
                worm.setBaby(true);
                worm.setMeals(context.getItemInHand().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag().getIntOr("Meals", 0));
                worm.tame(p);
                p.setItemInHand(context.getHand(), new ItemStack(net.minecraft.world.item.Items.BUCKET));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class Egg extends Item {
        private final Supplier<EntityType<SandWorm>> type;
        Egg(Properties p, Supplier<EntityType<SandWorm>> type) { super(p); this.type = type; }
        @Override public InteractionResult useOn(UseOnContext context) {
            if (context.getLevel() instanceof ServerLevel level) {
                BlockPos at = context.getClickedPos().relative(context.getClickedFace());
                if (type.get().spawn(level, at, EntitySpawnReason.SPAWN_ITEM_USE) == null) return InteractionResult.FAIL;
                context.getItemInHand().consume(1, context.getPlayer());
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Tells your nearby worms to wait, or to follow again. */
    public static final class Whistle extends Item {
        Whistle(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                var mine = server.getEntitiesOfClass(SandWorm.class, player.getBoundingBox().inflate(96), w -> w.isOwnedBy(player));
                mine.forEach(SandWorm::toggleWait);
                server.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 2f, 1.6f);
                player.displayClientMessage(Component.literal(mine.isEmpty() ? "No worm of yours is close enough."
                        : "Whistled to " + mine.size() + " worm(s)."), true);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 30);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Right click: a shockwave that hurls back and wounds everything near you. */
    public static final class ElderBlade extends Item {
        ElderBlade(Properties p) { super(p); }
        @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(9),
                        e -> e != player && !(e instanceof SandWorm w && w.isTamed()))) {
                    e.hurtServer(server, server.damageSources().playerAttack(player), 30f);
                    e.knockback(2.0, player.getX() - e.getX(), player.getZ() - e.getZ());
                }
                server.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1, player.getZ(), 20, 4, 0.5, 4, 0);
                server.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.5f, 0.8f);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 120);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
