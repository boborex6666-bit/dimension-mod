package sandmaw.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import sandmaw.Content;
import sandmaw.Sandmaw;
import sandmaw.entity.SandWorm;

/** Takes full-size pictures for the mod's project page. Nothing is edited afterwards. */
@SuppressWarnings("UnstableApiUsage")
public class Gallery implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            var server = game.getServer();
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(16);
                mc.options.hideGui = true;
            });
            server.runCommand("gamemode spectator @a");
            server.runCommand("execute in sandmaw:dunes run tp @a 0 120 0");
            context.waitTicks(200);

            // a dune worm out in the open, late in the day
            server.runCommand("time set 11300");
            worm(context, game, "dune_sea", "dune_worm", 15, 5, 13, 1, 3, -5, "01_dune_worm");
            worm(context, game, "ember_wastes", "ember_worm", 3, 3, 17, 0, 3.5, 4, "02_ember_maw");
            server.runCommand("time set 6000");
            worm(context, game, "bone_flats", "slate_worm", -17, 8, 12, -1, 2, -7, "03_slate_worm");
            server.runCommand("time set 11800");
            worm(context, game, "dune_sea", "grandfather_worm", 34, 9, 36, 0, 8, -10, "04_grandfather");

            // the oasis
            server.runCommand("time set 3000");
            kill(context, game);
            run(game, "tp @a 90 82 122 180 22");
            context.waitTicks(400);
            shot(context, "05_oasis");

            // a camp with cloth roofs, at dusk
            server.runCommand("time set 12600");
            int[] camp = server.computeOnServer(s -> flat(s, "dune_sea", 2, -8, 8));
            look(game, camp[0] + 10, camp[1] + 5, camp[2] + 12, camp[0], camp[1] + 2, camp[2]);
            context.waitTicks(300);
            kill(context, game);
            server.runOnServer(s -> camp(s.getLevel(Sandmaw.DUNES), camp[0], camp[1], camp[2]));
            context.waitTicks(200);
            shot(context, "06_camp");

            // really riding one
            server.runCommand("time set 9000");
            int[] track = server.computeOnServer(s -> flat(s, "dune_sea", 4, -30, 40));
            run(game, "tp @a " + track[0] + " " + (track[1] + 20) + " " + track[2] + " 0 0");
            context.waitTicks(300);
            kill(context, game);
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a resistance 600 4 true");
            server.runCommand("attribute @p minecraft:camera_distance base set 15");
            run(game, "tp @a " + track[0] + " " + track[1] + " " + (track[2] - 8) + " 0 18");
            context.waitTicks(60);
            server.runOnServer(s -> {
                ServerPlayer p = player(s);
                ServerLevel level = (ServerLevel) p.level();
                SandWorm worm = Content.DUNE_WORM.spawn(level, new BlockPos(track[0], track[1], track[2]), EntitySpawnReason.EVENT);
                worm.tame(p);
                use(p, worm, Content.HARNESS);
                use(p, worm, Items.AIR);
            });
            context.waitTicks(40);
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.getInput().holdKeyFor(o -> o.keyUp, 30);
            context.waitTicks(5);
            shot(context, "07_riding");
            context.getInput().holdKey(o -> o.keyUp);
            context.getInput().holdKeyFor(o -> o.keyJump, 9);
            shot(context, "08_leap");
            context.getInput().releaseKey(o -> o.keyUp);
            context.waitTicks(60);
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

            // everything in the creative tab
            server.runCommand("gamemode creative @a");
            server.runCommand("clear @a");
            context.runOnClient(mc -> mc.options.hideGui = false);
            context.waitTicks(100);
            context.getInput().pressKey(o -> o.keyInventory);
            context.waitTicks(20);
            context.runOnClient(mc -> {
                var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Sandmaw.id("all"));
                for (var method : mc.screen.getClass().getMethods()) {
                    if (!method.getName().equals("setSelectedItemGroup")) continue;
                    try {
                        method.invoke(mc.screen, tab);
                    } catch (ReflectiveOperationException e) {
                        throw new RuntimeException(e);
                    }
                }
            });
            context.waitTicks(20);
            shot(context, "09_creative_tab");
            context.runOnClient(mc -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
            });
        }

        // the temple in an ordinary world, as a player would come across it
        try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("sandmaw")).create()) {
            var server = game.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("time set 2000");
            server.runCommand("weather clear 100000");
            BlockPos found = server.computeOnServer(s -> s.overworld().findNearestMapStructure(
                    net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE, Sandmaw.id("temple")),
                    BlockPos.ZERO, 100, false));
            Sandmaw.LOG.info("GALLERY temple at " + found);
            run2(game, "tp @a " + found.getX() + " 150 " + (found.getZ() + 90) + " 180 30");
            context.waitTicks(400);
            int[] middle = server.computeOnServer(s -> {
                var chunk = s.overworld().getChunk(found.getX() >> 4, found.getZ() >> 4);
                for (var start : chunk.getAllStarts().values()) {
                    if (!start.isValid()) continue;
                    var box = start.getBoundingBox();
                    return new int[] {box.getCenter().getX(), box.minY(), box.getCenter().getZ(), box.getXSpan(), box.getYSpan()};
                }
                return new int[] {found.getX(), 70, found.getZ(), 64, 30};
            });
            Sandmaw.LOG.info("GALLERY temple box " + java.util.Arrays.toString(middle));
            double reach = middle[3] * 0.75;
            run2(game, String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f 148 24", middle[0] + reach * 0.62,
                    middle[1] + middle[4] * 0.6 + reach * 0.45, middle[2] + reach));
            context.waitTicks(400);
            shot(context, "10_temple");
        }
    }

    /** Sets one worm down on open ground (head towards +z) and looks at it from the given offset. */
    private void worm(ClientGameTestContext context, TestSingleplayerContext game, String biome, String kind,
            double cx, double cy, double cz, double tx, double ty, double tz, String name) {
        var server = game.getServer();
        boolean big = kind.startsWith("grandfather");
        int[] at = server.computeOnServer(s -> flat(s, biome, big ? 5 : 3, big ? -60 : -28, 14));
        look(game, at[0] + cx, at[1] + cy, at[2] + cz, at[0] + tx, at[1] + ty, at[2] + tz);
        context.waitTicks(300);
        kill(context, game);
        run(game, "summon sandmaw:" + kind + " " + at[0] + " " + at[1] + " " + at[2] + " {NoAI:1b,Rotation:[0f,0f]}");
        context.waitTicks(100);
        shot(context, name);
    }

    /** Open ground in a biome: no more than {@code slope} blocks of rise along the stretch from z+back to z+front. */
    private static int[] flat(MinecraftServer s, String biome, int slope, int back, int front) {
        ServerLevel level = s.getLevel(Sandmaw.DUNES);
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        for (int ring = 4; ring < 120; ring++) for (int a = 0; a < ring * 6; a++) {
            double angle = a * Math.PI * 2 / (ring * 6);
            int x = (int) (Math.cos(angle) * ring * 48), z = (int) (Math.sin(angle) * ring * 48);
            boolean inside = true;
            for (int[] d : new int[][] {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}}) {
                var key = level.getBiome(new BlockPos(x + d[0], 70, z + d[1])).unwrapKey();
                inside &= key.isPresent() && key.get().identifier().equals(Sandmaw.id(biome));
            }
            if (!inside) continue;
            int low = 999, high = 0;
            for (int dz = back; dz <= front; dz += 4) for (int dx = -4; dx <= 4; dx += 4) {
                int h = generator.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                low = Math.min(low, h);
                high = Math.max(high, h);
            }
            if (high - low > slope) continue;
            level.getChunk(x >> 4, z >> 4);
            return new int[] {x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z};
        }
        throw new IllegalStateException("no open ground in " + biome);
    }

    /** Two cloth roofs on poles, lanterns, a thumper and a rider's baby worm. */
    private static void camp(ServerLevel level, int cx, int y, int cz) {
        for (int x = -10; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            for (int up = 0; up < 6; up++) level.setBlockAndUpdate(new BlockPos(cx + x, y + up, cz + z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(cx + x, y - 1, cz + z), Content.DUNE_SAND.defaultBlockState());
        }
        for (int[] roof : new int[][] {{-7, -5}, {1, -4}}) {
            for (int x : new int[] {0, 6}) for (int z : new int[] {0, 6}) for (int up = 0; up < 3; up++)
                level.setBlockAndUpdate(new BlockPos(cx + roof[0] + x, y + up, cz + roof[1] + z), Content.TARP_POLE.defaultBlockState());
            for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) {
                if ((x == 0 || x == 6) && (z == 0 || z == 6)) continue;
                level.setBlockAndUpdate(new BlockPos(cx + roof[0] + x, y + 2, cz + roof[1] + z), Content.TARP.defaultBlockState());
            }
            level.setBlockAndUpdate(new BlockPos(cx + roof[0] + 3, y, cz + roof[1] + 3), Content.NECTAR_LANTERN.defaultBlockState());
        }
        level.setBlockAndUpdate(new BlockPos(cx + 1, y, cz + 5), Content.NECTAR_LANTERN.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(cx - 2, y, cz + 5), Content.LURE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(cx - 8, y, cz + 4), Content.PALM_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(cx - 8, y, cz + 3), Content.HIDE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(cx - 8, y + 1, cz + 3), Content.NECTAR_LANTERN.defaultBlockState());
        SandWorm baby = Content.DUNE_WORM.spawn(level, new BlockPos(cx + 4, y, cz + 5), EntitySpawnReason.EVENT);
        baby.setBaby(true);
        baby.setNoAi(true);
        baby.setYRot(40f);
        baby.yBodyRot = baby.yHeadRot = 40f;
    }

    private static void kill(ClientGameTestContext context, TestSingleplayerContext game) {
        run(game, "kill @e[type=!player]");
        context.waitTicks(25);
        run(game, "kill @e[type=!player]");
        context.waitTicks(25);
        run(game, "kill @e[type=item]");
        context.waitTicks(10);
    }

    private static void use(ServerPlayer p, SandWorm worm, Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        p.interactOn(worm, InteractionHand.MAIN_HAND);
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private static void look(TestSingleplayerContext game, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - (y + 1.62), dz = tz - z;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        run(game, String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private static void run(TestSingleplayerContext game, String command) {
        game.getServer().runCommand("execute in sandmaw:dunes run " + command);
    }

    private static void run2(TestSingleplayerContext game, String command) {
        game.getServer().runCommand("execute in minecraft:overworld run " + command);
    }

    private static void shot(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1920, 1080));
    }
}
