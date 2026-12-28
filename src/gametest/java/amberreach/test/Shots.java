package amberreach.test;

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
            context.runOnClient(mc -> mc.options.renderDistance().set(7));
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("give @a amberreach:ring_key");
            context.waitTicks(10);
            context.getInput().pressMouse(1);          // really use the key
            context.waitTicks(400);
            shot(context, game, "01_arrival");
            look(context, game, "-18 72 -8 facing -40 70 -28", "02_shrine");
            look(context, game, "18 80 -28 facing 42 82 -52", "03_spire");
            look(context, game, "22 72 38 facing 38 65 22", "04_ruin");
            look(context, game, "0 78 -128 facing 0 66 -152", "05_arena");

            server.runCommand("execute in amberreach:reach run tp @a 0.5 66 14.5 180 8");
            String in = "execute in amberreach:reach run summon amberreach:";
            server.runCommand(in + "shardling -3 65 9 {NoAI:1b,Rotation:[0f,0f]}");
            server.runCommand(in + "keeper 0 64 7 {NoAI:1b,Rotation:[0f,0f]}");
            server.runCommand(in + "strider 3.5 64 9 {NoAI:1b,Rotation:[30f,0f]}");
            context.waitTicks(40);
            shot(context, game, "06_mobs");

            server.runCommand("execute in amberreach:reach run tp @a 100.5 90 100.5 180 5");
            String[] blocks = {"ringstone", "rune_ringstone", "amber_glass", "sunshard_cluster", "amber_sand", "amber_urn"};
            for (int i = 0; i < blocks.length; i++)
                server.runCommand("execute in amberreach:reach run setblock " + (97 + i) + " 91 96 amberreach:" + blocks[i]);
            server.runCommand("clear @a");
            for (String item : new String[] {"ring_key", "sunshard", "halo_blade", "orbit_charm", "keeper_core", "amber_urn"})
                server.runCommand("give @a amberreach:" + item);
            server.runCommand("execute in amberreach:reach run setblock 100 89 100 minecraft:barrier");
            context.waitTicks(40);
            shot(context, game, "07_blocks_items");

            // really use the blade and the charm, in survival, to catch crashes
            server.runCommand("execute in amberreach:reach run tp @a 0.5 64 0.5 180 0");
            server.runCommand("clear @a");
            server.runCommand("gamemode survival @a");
            for (String item : new String[] {"halo_blade", "orbit_charm"}) {
                server.runCommand("item replace entity @a weapon.mainhand with amberreach:" + item);
                context.waitTicks(20);
                context.getInput().pressMouse(1);
                context.waitTicks(10);
                context.takeScreenshot("08_used_" + item);
                context.waitTicks(100);
            }
            server.runCommand("item replace entity @a weapon.mainhand with amberreach:ring_key");
            context.waitTicks(20);
            context.getInput().pressMouse(1);
            context.waitTicks(200);
            shot(context, game, "09_back_home");
        }
    }

    private void look(ClientGameTestContext context, TestSingleplayerContext game, String where, String name) {
        game.getServer().runCommand("execute in amberreach:reach run tp @a " + where);
        context.waitTicks(40);
        shot(context, game, name);
    }

    private void shot(ClientGameTestContext context, TestSingleplayerContext game, String name) {
        game.getClientWorld().waitForChunksRender(6000);
        context.takeScreenshot(name);
    }
}
