package sandmaw.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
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
    private static final int SMALL_W = 640, SMALL_H = 360;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.getInput().resizeWindow(SMALL_W, SMALL_H);
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            var server = game.getServer();
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(12);
                mc.options.fovEffectScale().set(0.0);   // flying must not widen the view
                mc.options.hideGui = true;
            });
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear 1000000");
            server.runCommand("execute in sandmaw:dunes run tp @a 0 120 0");
            context.waitTicks(200);

            panorama(context, game);
            if (Boolean.TRUE) return;   // panorama only
            creativeTab(context, game);

            // the Grandfather, with someone in worm hide for scale
            int[] at = ground(context, game, "dune_sea", 5, -60, 14, 34, 9, 36, 0, 8, -10);
            run(game, "summon sandmaw:grandfather_worm " + at[0] + " " + at[1] + " " + at[2] + " {NoAI:1b,Rotation:[0f,0f]}");
            int sx = at[0] + 20, sz = at[2] + 19;
            int sy = server.computeOnServer(s -> s.getLevel(Sandmaw.DUNES).getHeight(Heightmap.Types.MOTION_BLOCKING, sx, sz));
            stand(game, sx, sy, sz, 145);
            snap(context, game, 800, "01_grandfather");

            at = ground(context, game, "dune_sea", 3, -28, 14, 15, 5, 13, 1, 3, -5);
            run(game, "summon sandmaw:dune_worm " + at[0] + " " + at[1] + " " + at[2] + " {NoAI:1b,Rotation:[0f,0f]}");
            snap(context, game, 1000, "02_dune_worm");

            at = ground(context, game, "ember_wastes", 3, -28, 14, 3, 3, 17, 0, 3.5, 4);
            run(game, "summon sandmaw:ember_worm " + at[0] + " " + at[1] + " " + at[2] + " {NoAI:1b,Rotation:[0f,0f]}");
            snap(context, game, 11600, "03_ember_maw");

            at = ground(context, game, "bone_flats", 3, -28, 14, -17, 8, 12, -1, 2, -7);
            run(game, "summon sandmaw:slate_worm " + at[0] + " " + at[1] + " " + at[2] + " {NoAI:1b,Rotation:[0f,0f]}");
            snap(context, game, 10800, "04_slate_worm");

            // the oasis
            kill(context, game);
            run(game, "tp @a 90 82 122 180 22");
            arrive(context);
            snap(context, game, 2500, "05_oasis");

            // a camp with cloth roofs, at dusk
            int[] camp = server.computeOnServer(s -> flat(s, "dune_sea", 2, -8, 8));
            look(game, camp[0] + 10, camp[1] + 5, camp[2] + 12, camp[0], camp[1] + 2, camp[2]);
            arrive(context);
            kill(context, game);
            server.runOnServer(s -> camp(s.getLevel(Sandmaw.DUNES), camp[0], camp[1], camp[2]));
            arrive(context);
            snap(context, game, 12400, "06_camp");

            // really riding one
            int[] track = server.computeOnServer(s -> flat(s, "dune_sea", 4, -30, 40));
            run(game, "tp @a " + track[0] + " " + (track[1] + 20) + " " + track[2] + " 0 0");
            arrive(context);
            kill(context, game);
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a resistance 9999 4 true");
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
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.TOOTH_SPEAR));
            });
            context.waitTicks(40);
            context.getInput().holdKeyFor(o -> o.keyUp, 20);
            context.waitTicks(10);
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.runOnClient(mc -> { mc.player.setYRot(28); mc.player.setXRot(-12); });
            context.waitTicks(10);
            snap(context, game, 1500, "07_riding");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.runOnClient(mc -> { mc.player.setYRot(-20); mc.player.setXRot(16); });
            context.waitTicks(10);
            snap(context, game, 11800, "08_riding_back");
            context.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(30); });
            context.getInput().pressKey(o -> sandmaw.client.SandmawClient.BURROW);
            context.getInput().holdKeyFor(o -> o.keyUp, 20);
            snap(context, game, 1800, "08b_dive");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }

        // the temple in an ordinary world, as a player would come across it
        try (TestSingleplayerContext game = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("sandmaw")).create()) {
            var server = game.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear 1000000");
            BlockPos found = server.computeOnServer(s -> s.overworld().findNearestMapStructure(
                    net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.STRUCTURE, Sandmaw.id("temple")),
                    BlockPos.ZERO, 100, false));
            run2(game, "tp @a " + found.getX() + " 150 " + (found.getZ() + 90) + " 180 30");
            context.waitTicks(300);
            int[] middle = server.computeOnServer(s -> {
                var chunk = s.overworld().getChunk(found.getX() >> 4, found.getZ() >> 4);
                for (var start : chunk.getAllStarts().values()) {
                    if (!start.isValid()) continue;
                    var box = start.getBoundingBox();
                    return new int[] {box.getCenter().getX(), box.minY(), box.getCenter().getZ(), box.getXSpan(), box.getYSpan()};
                }
                return new int[] {found.getX(), 70, found.getZ(), 64, 30};
            });
            double reach = middle[3] * 0.75;
            run2(game, String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f 148 24", middle[0] + reach * 0.62,
                    middle[1] + middle[4] * 0.6 + reach * 0.45, middle[2] + reach));
            arrive(context);
            snap(context, game, 1500, "09_temple");
        }
    }

    /** The six faces of the title screen backdrop, in the order the game expects. */
    private void panorama(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        int[] at = server.computeOnServer(s -> flat(s, "dune_sea", 4, -30, 30));
        run(game, "tp @a " + at[0] + " " + (at[1] + 9) + " " + at[2] + " 0 0");
        context.waitTicks(400);
        kill(context, game);
        // each worm lies side-on inside one face, so no seam runs through it
        worm(game, at, "grandfather_worm", 0, 62);
        worm(game, at, "dune_worm", 90, 45);
        worm(game, at, "slate_worm", 180, 55);
        worm(game, at, "ember_worm", 270, 42);
        server.runCommand("time set 11500");
        context.waitTicks(60);
        context.runOnClient(mc -> {
            for (var e : mc.level.entitiesForRendering())
                if (e instanceof SandWorm w) Sandmaw.LOG.info("GALLERY worm " + w.getType() + " " + w.blockPosition() + " from " + mc.player.blockPosition());
        });
        server.runCommand("tick freeze");
        context.waitTicks(20);
        context.getInput().resizeWindow(1024, 1024);
        context.runOnClient(mc -> mc.options.fov().set(90));
        float[][] look = {{0, 0}, {90, 0}, {180, 0}, {-90, 0}, {0, -90}, {0, 90}};
        for (int i = 0; i < 6; i++) {
            float yaw = look[i][0], pitch = look[i][1];
            context.runOnClient(mc -> {
                mc.player.setYRot(yaw);
                mc.player.setXRot(pitch);
                mc.player.yRotO = yaw;
                mc.player.xRotO = pitch;
            });
            context.waitTicks(20);
            context.takeScreenshot("panorama_" + i);
        }
        server.runCommand("tick unfreeze");
        context.runOnClient(mc -> mc.options.fov().set(70));
        context.getInput().resizeWindow(SMALL_W, SMALL_H);
    }

    private static void worm(TestSingleplayerContext game, int[] from, String kind, int direction, int distance) {
        double d = Math.toRadians(direction), r = Math.toRadians(direction + 90);
        double half = kind.startsWith("grandfather") ? 6 : 13;
        double x = from[0] - Math.sin(d) * distance - Math.sin(r) * half;
        double z = from[2] + Math.cos(d) * distance + Math.cos(r) * half;
        // on whatever ground is there, or the worm is buried and the game does not draw it
        // the middle height of the ground under the length of the body, so a single spire does not lift it
        int y = game.getServer().computeOnServer(s -> {
            ServerLevel level = s.getLevel(Sandmaw.DUNES);
            int[] heights = new int[9];
            for (int i = 0; i < heights.length; i++) {
                int px = (int) Math.floor(x + Math.sin(r) * i * half / 3), pz = (int) Math.floor(z - Math.cos(r) * i * half / 3);
                level.getChunk(px >> 4, pz >> 4);
                heights[i] = level.getHeight(Heightmap.Types.MOTION_BLOCKING, px, pz);
            }
            java.util.Arrays.sort(heights);
            Sandmaw.LOG.info("GALLERY ground under " + kind + " " + java.util.Arrays.toString(heights));
            return heights[4];
        });
        run(game, String.format(Locale.ROOT, "summon sandmaw:%s %.1f %d %.1f {NoAI:1b,Rotation:[%df,0f]}",
                kind, x, y + 1, z, direction + 90));
    }

    private void creativeTab(ClientGameTestContext context, TestSingleplayerContext game) {
        var server = game.getServer();
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        kill(context, game);
        context.getInput().resizeWindow(1920, 1080);
        context.runOnClient(mc -> {
            mc.options.hideGui = false;
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
        });
        context.waitTicks(40);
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
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(20);
        context.takeScreenshot("10_creative_tab");
        context.runOnClient(mc -> {
            mc.setScreen(null);
            mc.options.hideGui = true;
        });
        context.getInput().resizeWindow(SMALL_W, SMALL_H);
        server.runCommand("gamemode spectator @a");
    }

    /** Turns the shader pack on or off through Iris's public API. */
    private static void shaders(ClientGameTestContext context, boolean on) {
        context.runOnClient(mc -> {
            try {
                var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                var iris = api.getMethod("getInstance").invoke(null);
                var config = api.getMethod("getConfig").invoke(iris);
                Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
                        .getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
                Sandmaw.LOG.info("GALLERY shaders " + on + ", in use: " + api.getMethod("isShaderPackInUse").invoke(iris));
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        context.waitTicks(20);
    }

    /** Waits until the terrain around the camera has arrived and been drawn. */
    private static void arrive(ClientGameTestContext context) {
        context.waitTicks(100);
        attempt(context, "chunks", mc -> {
            int x = mc.player.chunkPosition().x, z = mc.player.chunkPosition().z;
            for (int dx = -6; dx <= 6; dx += 3) for (int dz = -6; dz <= 6; dz += 3)
                if (!mc.level.getChunkSource().hasChunk(x + dx, z + dz)) return false;
            return true;
        });
        for (int i = 0; i < 3; i++) {
            context.waitTicks(60);
            attempt(context, "meshes", mc -> mc.levelRenderer.hasRenderedAllSections());
        }
    }

    /** A picture taken a little early beats losing the whole run. */
    private static void attempt(ClientGameTestContext context, String what,
            java.util.function.Predicate<net.minecraft.client.Minecraft> ready) {
        try {
            context.waitFor(ready, 600);
        } catch (AssertionError e) {
            Sandmaw.LOG.info("GALLERY gave up waiting for " + what);
        }
    }

    /** Finds open ground, flies the camera to the given offset from it and clears it. */
    private int[] ground(ClientGameTestContext context, TestSingleplayerContext game, String biome, int slope, int back, int front,
            double cx, double cy, double cz, double tx, double ty, double tz) {
        int[] at = game.getServer().computeOnServer(s -> flat(s, biome, slope, back, front));
        look(game, at[0] + cx, at[1] + cy, at[2] + cz, at[0] + tx, at[1] + ty, at[2] + tz);
        arrive(context);
        kill(context, game);
        return at;
    }

    private static void stand(TestSingleplayerContext game, int x, int y, int z, int yaw) {
        run(game, "summon armor_stand " + x + " " + y + " " + z + " {ShowArms:1b,NoBasePlate:1b,Rotation:[" + yaw + "f,0f],"
                + "Pose:{RightArm:[-50f,0f,0f],LeftArm:[0f,0f,-10f]},equipment:{head:{id:\"sandmaw:wormhide_hood\"},"
                + "chest:{id:\"sandmaw:wormhide_coat\"},legs:{id:\"sandmaw:wormhide_leggings\"},"
                + "feet:{id:\"sandmaw:wormhide_boots\"},mainhand:{id:\"sandmaw:tooth_spear\"}}}");
    }

    /** Full size for long enough that the shader's smoothing settles, then the picture. */
    private static void snap(ClientGameTestContext context, TestSingleplayerContext game, int time, String name) {
        game.getServer().runCommand("time set " + time);
        shaders(context, true);
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(30);
        attempt(context, name, mc -> mc.levelRenderer.hasRenderedAllSections());
        context.waitTicks(20);
        context.takeScreenshot(name);
        Sandmaw.LOG.info("GALLERY sections " + context.computeOnClient(mc -> mc.levelRenderer.getSectionStatistics()));
        context.getInput().resizeWindow(SMALL_W, SMALL_H);
        shaders(context, false);
        Sandmaw.LOG.info("GALLERY took " + name);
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
            boolean clear = true;
            for (int dz = back; dz <= 28; dz += 3) for (int dx = -9; dx <= 24; dx += 3)
                clear &= level.getChunk((x + dx) >> 4, (z + dz) >> 4) != null
                        && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) <= high + 3;
            if (!clear) continue;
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
}
