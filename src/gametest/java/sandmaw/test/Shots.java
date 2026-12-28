package sandmaw.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Plays the real client and takes pictures. */
@SuppressWarnings("UnstableApiUsage")
public class Shots implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            var server = game.getServer();
            context.runOnClient(mc -> mc.options.renderDistance().set(10));
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("give @a sandmaw:dune_heart");
            context.waitTicks(10);
            context.getInput().pressMouse(1);   // really use the Dune Heart
            context.waitTicks(400);
            shot(context, "01_arrival");
            run(game, "tp @a 90 82 122 180 22");
            context.waitTicks(200);
            shot(context, "02_oasis");

            run(game, "tp @a 0.5 110 0.5 0 0");
            context.waitTicks(100);
            run(game, "fill -45 89 -5 45 89 85 sandmaw:dune_sand");
            run(game, "tp @a 0.5 101 -12.5 0 10");
            run(game, "summon sandmaw:dune_worm -18 90 30 {NoAI:1b,Rotation:[145f,0f]}");
            run(game, "summon sandmaw:ember_worm 0 90 24 {NoAI:1b,Rotation:[180f,0f]}");
            run(game, "summon sandmaw:slate_worm 20 90 32 {NoAI:1b,Rotation:[215f,0f]}");
            context.waitTicks(100);
            shot(context, "03_worms");
            run(game, "kill @e[type=!player]");
            context.waitTicks(40);
            run(game, "kill @e[type=item]");
            run(game, "tp @a 0.5 108 -20.5 0 8");
            run(game, "summon sandmaw:grandfather_worm 0 90 50 {NoAI:1b,Rotation:[145f,0f]}");
            context.waitTicks(100);
            shot(context, "04_grandfather_and_corpses");

            server.runCommand("clear @a");
            for (String item : new String[] {"thumper", "netherite_thumper", "worm_tooth", "worm_skin",
                    "grandfather_tooth", "tooth_sword", "tooth_spear", "grandfather_blade", "grandfather_spear"})
                server.runCommand("give @a sandmaw:" + item);
            context.waitTicks(20);
            shot(context, "05_items");

            run(game, "kill @e[type=!player]");
            server.runCommand("clear @a");
            server.runCommand("execute in minecraft:overworld run tp @a 0 200 0");
            context.waitTicks(100);
            server.runCommand("execute in minecraft:overworld as @p at @s run locate structure sandmaw:worm_temple");
            server.runOnServer(s -> {
                var level = s.overworld();
                var at = level.findNearestMapStructure(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.STRUCTURE, sandmaw.Sandmaw.id("temple")),
                        net.minecraft.core.BlockPos.ZERO, 100, false);
                var player = s.getPlayerList().getPlayers().get(0);
                level.getChunk(at.getX() >> 4, at.getZ() >> 4);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ() + 70);
                player.teleportTo(level, at.getX(), Math.max(y, 90) + 25, at.getZ() + 75, java.util.Set.of(), 180, 20, true);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.waitTicks(400);
            shot(context, "06_temple");
        }
    }

    private void run(TestSingleplayerContext game, String command) {
        game.getServer().runCommand("execute in sandmaw:dunes run " + command);
    }

    private void shot(ClientGameTestContext context, String name) {
        context.waitTicks(60);
        context.takeScreenshot(name);
    }
}
