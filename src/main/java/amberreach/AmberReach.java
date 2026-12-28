package amberreach;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AmberReach implements ModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("amberreach");
    static final String DIM = "amberreach:reach";

    public static volatile ChunkGenerator generator;
    static AmberReach INSTANCE;
    private int arenaIn = -1;
    private int furnishIn = -1;
    private int releaseIn = -1;
    private final Map<UUID, Integer> travelling = new HashMap<>();
    private final Set<UUID> inside = new HashSet<>();
    private int ticks;
    private int testTicks = -1;

    static boolean isReach(net.minecraft.world.level.Level level) {
        return level.dimension().toString().contains(DIM);
    }

    static ServerLevel reach(MinecraftServer server) {
        for (ServerLevel l : server.getAllLevels()) if (isReach(l)) return l;
        return null;
    }

    static boolean run(MinecraftServer server, String command) {
        try {
            server.getCommands().getDispatcher().execute(command,
                    server.createCommandSourceStack().withSuppressedOutput());
            return true;
        } catch (CommandSyntaxException e) {
            LOG.warn("Command failed: {} -> {}", command, e.getMessage());
            return false;
        }
    }

    private static void as(ServerPlayer p, String command) {
        run(((ServerLevel) p.level()).getServer(), "execute as " + p.getScoreboardName() + " at @s run " + command);
    }

    @Override
    public void onInitialize() {
        INSTANCE = this;
        Content.register();
        ServerWorldEvents.LOAD.register((server, level) -> {
            if (isReach(level)) generator = level.getChunkSource().getGenerator();
        });
        ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
            if (isReach(level) && chunk.getPos().x == 0 && chunk.getPos().z == -6) furnishIn = 40;
            if (isReach(level) && chunk.getPos().x == 0 && chunk.getPos().z == -10) arenaIn = 40;
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            travelling.clear(); inside.clear(); generator = null; furnishIn = arenaIn = releaseIn = testTicks = -1;
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);

        // No respawn points inside, so death always sends you home
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            var block = world.getBlockState(hit.getBlockPos()).getBlock();
            if (isReach(world) && (block instanceof BedBlock || block instanceof RespawnAnchorBlock))
                return InteractionResult.FAIL;
            return InteractionResult.PASS;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
                dispatcher.register(Commands.literal("ringhome").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (isReach(p.level())) goHome(p);
                    return 1;
                })));
    }

    void begin(ServerPlayer p) {
        if (travelling.containsKey(p.getUUID())) return;
        travelling.put(p.getUUID(), 60);
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        if (!isReach(p.level())) {
            run(server, "execute in " + DIM + " run forceload add -96 -192 95 63");
        }
        as(p, "title @s times 10 40 20");
        as(p, "title @s title {text:\"The ring turns...\",color:\"gold\"}");
        as(p, "playsound minecraft:block.portal.trigger master @s ~ ~ ~ 0.7 1.2");
    }

    private void tick(MinecraftServer server) {
        ticks++;
        if (furnishIn > 0 && --furnishIn == 0) furnish(server, reach(server));
        if (arenaIn > 0 && --arenaIn == 0)
            run(server, "execute in " + DIM + " run summon amberreach:keeper 0 65 -152 {PersistenceRequired:1b}");
        if (releaseIn > 0 && --releaseIn == 0) run(server, "execute in " + DIM + " run forceload remove all");
        for (var it = travelling.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) { it.remove(); continue; }
            int left = e.getValue() - 1;
            e.setValue(left);
            if (left % 4 == 0) as(p, "particle minecraft:end_rod ~ ~1 ~ 0.8 1 0.8 0.1 25");
            if (left > 0) continue;
            it.remove();
            if (isReach(p.level())) goHome(p); else enter(server, p);
        }
        if (ticks % 20 == 0) {
            Set<UUID> now = new HashSet<>();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!isReach(p.level())) continue;
                now.add(p.getUUID());
                as(p, "effect give @s minecraft:night_vision 15 0 true");
                if (!inside.contains(p.getUUID())) welcome(p);
            }
            inside.clear();
            inside.addAll(now);
        }
        if (ticks % 200 == 0) spawnShardlings(server);
        if (Boolean.getBoolean("amberreach.test")) selfTest(server);
    }

    private void enter(MinecraftServer server, ServerPlayer p) {
        saveHome(server, p);
        releaseIn = 200;
        run(server, "execute in " + DIM + " run tp " + p.getScoreboardName() + " 0.5 64 0.5 180 -12");
    }

    private void welcome(ServerPlayer p) {
        as(p, "title @s title {text:\"The Amber Reach\",color:\"gold\"}");
        as(p, "title @s subtitle {text:\"Walk to the light\",color:\"yellow\"}");
        as(p, "playsound minecraft:block.bell.resonate master @s ~ ~ ~ 1 0.6");
        as(p, "tellraw @s {text:\"Use the Ring Key again, or type /ringhome, to go back.\",color:\"gray\"}");
    }

    private static Path homeFile(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("amberreach-homes.properties");
    }

    private static Properties homes(MinecraftServer server) {
        Properties props = new Properties();
        if (Files.exists(homeFile(server))) {
            try (Reader r = Files.newBufferedReader(homeFile(server))) { props.load(r); }
            catch (IOException e) { LOG.warn("Could not read homes", e); }
        }
        return props;
    }

    private static void saveHome(MinecraftServer server, ServerPlayer p) {
        String dim = "minecraft:overworld";
        for (String d : new String[] {"minecraft:the_nether", "minecraft:the_end"})
            if (p.level().dimension().toString().contains(d)) dim = d;
        Properties props = homes(server);
        props.setProperty(p.getStringUUID(), dim + " run tp " + p.getScoreboardName() + " "
                + p.getX() + " " + p.getY() + " " + p.getZ());
        try (Writer w = Files.newBufferedWriter(homeFile(server))) { props.store(w, null); }
        catch (IOException e) { LOG.warn("Could not save home", e); }
    }

    private static void goHome(ServerPlayer p) {
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        String home = homes(server).getProperty(p.getStringUUID());
        if (home == null || !run(server, "execute in " + home))
            run(server, "execute in minecraft:overworld run spreadplayers 0 0 0 24 false " + p.getScoreboardName());
    }

    /** Chest and guards. Runs once, when the vault's chunk is first generated. */
    private void furnish(MinecraftServer server, ServerLevel level) {
        level.setBlock(new BlockPos(0, 65, -96), Blocks.CHEST.defaultBlockState(), 2);
        String in = "execute in " + DIM + " run ";
        run(server, in + "item replace block 0 65 -96 container.13 with amberreach:halo_blade");
        run(server, in + "item replace block 0 65 -96 container.11 with minecraft:golden_apple 3");
        run(server, in + "item replace block 0 65 -96 container.15 with amberreach:sunshard 2");
        for (int x : new int[] {-8, 8})
            run(server, in + "summon amberreach:shardling " + x + " 65 -88 {PersistenceRequired:1b}");
        for (String at : new String[] {"8 64 -14", "-22 64 -40", "26 64 8"})
            run(server, in + "summon amberreach:strider " + at + " {PersistenceRequired:1b}");
    }

    private void spawnShardlings(MinecraftServer server) {
        ServerLevel level = reach(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (level == null || p.level() != level || p.isCreative() || p.isSpectator()) continue;
            if (level.getEntities(Content.SHARDLING, p.getBoundingBox().inflate(40), e -> true).size() >= 3) continue;
            double a = level.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) (p.getX() + Math.cos(a) * 24), z = (int) (p.getZ() + Math.sin(a) * 24);
            if (Math.abs(x) < 30 && Math.abs(z) < 30 || !level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < Shape.GROUND + 8) Content.SHARDLING.spawn(level, new BlockPos(x, y, z), EntitySpawnReason.EVENT);
        }
    }

    private void selfTest(MinecraftServer server) {
        testTicks++;
        String in = "execute in " + DIM + " ";
        if (testTicks == 20) {
            check("dimension registered", reach(server) != null);
            long start = System.currentTimeMillis();
            check("forceload reach", run(server, in + "run forceload add -96 -192 95 63"));
            LOG.info("SELFTEST arrival area generated in {} ms", System.currentTimeMillis() - start);
            for (String c : new String[] {
                    "title @s times 10 40 20",
                    "title @s title {text:\"The ring turns...\",color:\"gold\"}",
                    "playsound minecraft:block.portal.trigger master @s ~ ~ ~ 0.7 1.2",
                    "playsound minecraft:block.bell.resonate master @s ~ ~ ~ 1 0.6",
                    "particle minecraft:end_rod ~ ~1 ~ 0.8 1 0.8 0.1 25",
                    "effect give @s minecraft:night_vision 15 0 true",
                    "tellraw @s {text:\"x\",color:\"gray\"}",
                    "spreadplayers 0 0 0 24 false @s",
                    "ringhome"}) {
                var parsed = server.getCommands().getDispatcher().parse(c, server.createCommandSourceStack());
                check("parses " + c, !parsed.getReader().canRead() && parsed.getExceptions().isEmpty());
            }
            for (String d : new String[] {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"})
                check("forceload " + d, run(server, "execute in " + d + " run forceload add 1000 1000"));
        }
        if (testTicks == 400) {
            check("great ring", !reach(server).getBlockState(new BlockPos(44, 103, -96)).isAir());
            check("core", run(server, in + "if block 0 103 -96 amberreach:rune_ringstone"));
            check("chest has blade", run(server, in + "if items block 0 65 -96 container.13 amberreach:halo_blade"));
            check("shardlings", run(server, in + "if entity @e[type=amberreach:shardling]"));
            check("keeper", run(server, in + "if entity @e[type=amberreach:keeper]"));
            check("striders", run(server, in + "if entity @e[type=amberreach:strider]"));
            for (String r : new String[] {"ring_key", "halo_blade", "orbit_charm"})
                check("recipe " + r, server.getRecipeManager().getRecipes().stream()
                        .anyMatch(x -> x.id().toString().contains("amberreach:" + r)));
            check("dunes or rings far away", run(server, in + "run forceload add 600 600 700 700"));
            run(server, in + "run forceload remove all");
            LOG.info("SELFTEST DONE");
            server.halt(false);
        }
    }

    private static void check(String name, boolean ok) {
        LOG.info("SELFTEST {} {}", ok ? "PASS" : "FAIL", name);
    }
}
