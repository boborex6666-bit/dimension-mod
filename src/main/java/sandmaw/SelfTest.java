package sandmaw;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.structure.Structure;
import sandmaw.entity.Corpse;
import sandmaw.entity.SandWorm;

/** Runs only with -Dsandmaw.test=true, on the build server. */
final class SelfTest {
    private static int t;
    private static SandWorm worm;
    private static boolean leapt;

    static void tick(MinecraftServer server) {
        t++;
        ServerLevel dunes = server.getLevel(Sandmaw.DUNES);
        if (t == 20) {
            check("dimension", dunes != null);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "execute in sandmaw:dunes run forceload add -48 -48 127 127");
        }
        if (t == 200) {
            check("oasis nectar", find(dunes, 60, 60, 120, 120, Content.NECTAR_BLOCK));
            check("oasis palms", find(dunes, 60, 60, 120, 120, Content.PALM_LOG));
            worm = Content.DUNE_WORM.spawn(dunes, new BlockPos(0, 100, 0), EntitySpawnReason.EVENT);
            check("worm spawns", worm != null);
            var structures = server.overworld().findNearestMapStructure(
                    TagKey.create(Registries.STRUCTURE, Sandmaw.id("temple")), BlockPos.ZERO, 100, false);
            check("temple can be located", structures != null);
            for (String r : new String[] {"thumper", "netherite_thumper", "worm_harness", "worm_tarp", "worm_bait",
                    "tooth_sword", "tooth_spear", "grandfather_blade", "grandfather_spear", "tremor_compass"})
                check("recipe " + r, server.getRecipeManager().getRecipes().stream()
                        .anyMatch(x -> x.id().identifier().equals(Sandmaw.id(r))));
        }
        if (t == 300) {
            check("worm settled", worm.isAlive() && worm.getY() > 60);
            worm.burrow(dunes, 40);
            check("burrows", worm.isBurrowed());
        }
        if (t == 380) check("surfaces", !worm.isBurrowed());
        if (t >= 380 && t <= 450 && !leapt) {
            worm.leap(dunes, 0, 0);
            leapt = worm.getDeltaMovement().y > 0.5;
        }
        if (t == 451) check("leaps", leapt);
        if (t == 460) {
            worm.hurtServer(dunes, dunes.damageSources().genericKill(), 100000f);
            var corpses = dunes.getEntitiesOfClass(Corpse.class, worm.getBoundingBox().inflate(8), c -> true);
            check("leaves a corpse", !corpses.isEmpty());
            SandWorm boss = Content.GRANDFATHER.spawn(dunes, new BlockPos(40, 100, 40), EntitySpawnReason.EVENT);
            check("grandfather", boss != null && boss.getMaxHealth() > 1000);
        }
        if (t == 700) {
            LOG("SELFTEST DONE");
            server.halt(false);
        }
    }

    private static boolean find(ServerLevel level, int x0, int z0, int x1, int z1, net.minecraft.world.level.block.Block block) {
        for (BlockPos p : BlockPos.betweenClosed(x0, 62, z0, x1, 78, z1)) if (level.getBlockState(p).is(block)) return true;
        return false;
    }

    private static void LOG(String s) { Sandmaw.LOG.info(s); }

    private static void check(String name, boolean ok) { LOG("SELFTEST " + (ok ? "PASS " : "FAIL ") + name); }
}
