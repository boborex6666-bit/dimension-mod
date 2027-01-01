package sandmaw.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import sandmaw.entity.SandWorm;
import sandmaw.entity.Spine;

/** What you feel when a worm is near: the ground shaking, and the sand heaving above a buried one. */
public final class WormEffects {
    private static final Map<SandWorm, Double> FALLING = new WeakHashMap<>();
    private static float shake;

    /** How hard the view should tremble, after the player's Distortion Effects setting. */
    public static float shake() {
        return shake * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            shake = 0;
            return;
        }
        if (mc.isPaused()) return;
        double strongest = shake * 0.82;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof SandWorm worm) || !worm.spine.ready()) continue;
            double fall = worm.yOld - worm.getY();
            Double before = FALLING.put(worm, fall);
            double near = 1 - mc.player.distanceTo(worm) / (12 + 12 * worm.getScale());
            if (near <= 0) continue;
            double size = Math.min(1.2, worm.getScale() / 4);
            if (before != null && before > 0.5 && fall < 0.1) strongest = Math.max(strongest, near * size * 2);
            double moving = Math.min(1, worm.spine.stir() * 3);
            strongest = Math.max(strongest, near * size * moving * (worm.isBurrowed() ? 0.8 : 0.3));
            furrow(mc, worm);
        }
        shake = (float) Math.min(1.5, strongest);
        if (shake < 0.02f) shake = 0;
    }

    private static void furrow(Minecraft mc, SandWorm worm) {
        if (worm.spine.stir() < 0.03) return;
        float scale = worm.getScale();
        var random = mc.level.getRandom();
        for (int i = 0; i < Spine.JOINTS; i++) {
            if (worm.spine.depth(i) < scale * 0.8) continue;
            Vec3 joint = worm.spine.at(i, 1);
            int x = (int) Math.floor(joint.x), z = (int) Math.floor(joint.z);
            int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockState ground = mc.level.getBlockState(new BlockPos(x, y - 1, z));
            if (ground.isAir()) continue;
            var sand = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            for (int n = 0; n < 4; n++)
                mc.level.addParticle(sand, joint.x + (random.nextDouble() - 0.5) * scale * 1.6, y + 0.1,
                        joint.z + (random.nextDouble() - 0.5) * scale * 1.6, 0, 1.5, 0);
        }
    }
}
