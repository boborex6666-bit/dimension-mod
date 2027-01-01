package sandmaw.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The jointed body trailing behind a worm's head. Each joint is dragged after the one in front and
 * settles onto the ground, so the body bends round turns, drapes over dunes, arches out of a leap
 * and dives in head first. Server and client each work it out from where the head is, so the
 * hitboxes and the model agree.
 */
public final class Spine {
    public static final int JOINTS = WormShape.SEGMENTS + 1;
    private static final double MAX_BEND = Math.toRadians(25);

    private final Vec3[] joint = new Vec3[JOINTS];
    private final double[] depth = new double[JOINTS];
    private Vec3[] now, before;
    private Vec3 head;
    private double travelled, stir;

    public boolean ready() { return now != null; }

    /** Where joint i is drawn, part of the way from the last tick to this one. */
    public Vec3 at(int i, float partial) { return before[i].lerp(now[i], partial); }

    /** How far below the sand a joint is, in blocks. */
    public double depth(int i) { return depth[i]; }

    /** How fast the head is moving along the ground, in blocks a tick, smoothed. */
    public double stir() { return stir; }

    /** Lays the body out along a remembered shape: x and z of each joint relative to the head. */
    void shape(Vec3 origin, float[] offsets) {
        for (int i = 0; i < JOINTS; i++) joint[i] = origin.add(offsets[i * 2], 1, offsets[i * 2 + 1]);
        head = origin;
        now = null;
    }

    float[] offsets(Vec3 origin) {
        float[] out = new float[JOINTS * 2];
        for (int i = 0; i < JOINTS && ready(); i++) {
            out[i * 2] = (float) (now[i].x - origin.x);
            out[i * 2 + 1] = (float) (now[i].z - origin.z);
        }
        return out;
    }

    void tick(Level level, Vec3 pos, float yaw, float scale, boolean under, boolean wriggle) {
        double px = scale / 16.0;
        double r = Math.toRadians(yaw);
        Vec3 forward = new Vec3(-Math.sin(r), 0, Math.cos(r));
        boolean jumped = head != null && head.distanceToSqr(pos) > Math.max(36, 36 * scale * scale);
        double moved = head == null || jumped ? 0 : Math.hypot(pos.x - head.x, pos.z - head.z);
        head = pos;
        travelled += moved / Math.max(0.4, scale);
        stir += (moved - stir) * 0.2;

        double deep = under ? WormShape.SINK * px : 0;
        depth[0] = Mth.clamp(deep, depth[0] - 0.22 * scale, depth[0] + 0.22 * scale);
        for (int i = 1; i < JOINTS; i++) depth[i] += (depth[i - 1] - depth[i]) * 0.3;

        Vec3 neck = pos.add(forward.scale(8 * px)).add(0, height(0) * px - depth[0], 0);
        if (joint[0] == null || jumped) {
            for (int i = 0; i < JOINTS; i++) joint[i] = neck.subtract(forward.scale(15 * px * i));
        }
        joint[0] = neck;
        Vec3 heading = forward.scale(-1);
        for (int i = 1; i < JOINTS; i++) {
            Vec3 old = joint[i];
            // never pull a chunk in just to lie on it; the joint holds its height there
            double rest = level.hasChunk(Mth.floor(old.x) >> 4, Mth.floor(old.z) >> 4)
                    ? ground(level, old.x, Math.max(old.y + depth[i], joint[i - 1].y), old.z, scale) + height(i) * px - depth[i]
                    : old.y;
            double y = old.y > rest ? Math.max(rest, old.y - 0.45 - 0.1 * scale) : Math.min(rest, old.y + 0.25 * scale + 0.2);
            Vec3 to = new Vec3(old.x, y, old.z).subtract(joint[i - 1]);
            Vec3 dir = to.lengthSqr() < 1.0e-6 ? heading : to.normalize();
            double angle = Math.acos(Mth.clamp(dir.dot(heading), -1, 1));
            if (angle > MAX_BEND) {   // never folds back through itself
                Vec3 side = dir.subtract(heading.scale(dir.dot(heading)));
                side = side.lengthSqr() < 1.0e-6 ? new Vec3(0, 1, 0) : side.normalize();
                dir = heading.scale(Math.cos(MAX_BEND)).add(side.scale(Math.sin(MAX_BEND)));
            }
            joint[i] = joint[i - 1].add(dir.scale(15 * px));
            heading = dir;
        }

        // a sideways ripple while it travels
        Vec3[] next = joint.clone();
        double sway = wriggle ? Math.min(1, stir * 5 / Math.max(0.5, scale)) * 5 * px : 0;
        for (int i = 1; i < JOINTS; i++) {
            Vec3 along = joint[i - 1].subtract(joint[i]);
            Vec3 side = new Vec3(-along.z, 0, along.x);
            if (side.lengthSqr() > 1.0e-6)
                next[i] = joint[i].add(side.normalize().scale(Math.sin(travelled * 2.2 - i * 0.75) * sway * Math.min(1, i / 3.0)));
        }
        before = now == null || jumped ? next : now;
        now = next;
    }

    /** Height of a joint above the sand, in model pixels. */
    private static double height(int i) {
        return WormShape.size(Math.min(i, WormShape.SEGMENTS - 1)) / 2.0 + 1;
    }

    /** Top of the first solid block under a point; a long way down if there is none. */
    private static double ground(Level level, double x, double y, double z, float scale) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y + 1 + scale), Mth.floor(z));
        for (int up = 0; up < 6 && solid(level, at); up++) at.move(0, 1, 0);
        for (int down = 0; down < 32; down++) {
            if (solid(level, at)) return at.getY() + 1;
            at.move(0, -1, 0);
        }
        return at.getY();
    }

    private static boolean solid(Level level, BlockPos at) {
        return !level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }
}
