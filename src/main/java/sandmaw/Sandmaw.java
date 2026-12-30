package sandmaw;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sandmaw.entity.SandWorm;

public class Sandmaw implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("sandmaw");
    public static final ResourceKey<Level> DUNES = ResourceKey.create(Registries.DIMENSION, id("dunes"));
    private int ticks;

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath("sandmaw", path); }

    public static boolean inDunes(Level level) { return level.dimension() == DUNES; }

    @Override
    public void onInitialize() {
        Content.register();
        PayloadTypeRegistry.playC2S().register(BurrowPayload.TYPE, BurrowPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BurrowPayload.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof SandWorm worm) worm.toggleBurrow(context.player());
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> GuideBook.welcome(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WormBook.forget());
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        if (++ticks % 300 == 0) spawnWorms(server);
        if (Boolean.getBoolean("sandmaw.test")) SelfTest.tick(server);
    }

    /** Keeps a couple of wild worms roaming near each player in the dunes. */
    private void spawnWorms(MinecraftServer server) {
        ServerLevel level = server.getLevel(DUNES);
        if (level == null) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (level.getEntitiesOfClass(SandWorm.class, p.getBoundingBox().inflate(112), w -> !w.isTamed()).size() >= 2) continue;
            var random = level.getRandom();
            double a = random.nextDouble() * Math.PI * 2;
            int x = (int) (p.getX() + Math.cos(a) * 72), z = (int) (p.getZ() + Math.sin(a) * 72);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            String biome = level.getBiome(at).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
            EntityType<SandWorm> type = biome.equals("ember_wastes") ? Content.EMBER_WORM
                    : biome.equals("bone_flats") ? Content.SLATE_WORM : Content.DUNE_WORM;
            SandWorm worm = type.spawn(level, at, EntitySpawnReason.EVENT);
            if (worm != null && random.nextInt(6) == 0) worm.setBaby(true);
        }
    }
}
