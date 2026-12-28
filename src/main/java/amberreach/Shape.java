package amberreach;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** The terrain is a pure function of position, so chunks always agree with each other. */
public final class Shape {
    static final int GROUND = 63;           // top block of the flat base
    static final int MIN_Y = GROUND + 1;
    static final int MAX_Y = GROUND + 90;
    static final int LX = 0, LY = GROUND + 40, LZ = -96;   // great ring centre

    public static void fill(ChunkAccess chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int x = x0; x < x0 + 16; x++)
            for (int z = z0; z < z0 + 16; z++)
                for (int y = MIN_Y; y <= MAX_Y; y++) {
                    BlockState state = at(x, y, z);
                    if (state != null) chunk.setBlockState(pos.set(x, y, z), state);
                }
    }

    static BlockState at(int x, int y, int z) {
        // vault under the core
        int vx = Math.abs(x - LX), vz = Math.abs(z - LZ), vy = y - GROUND;
        if (vx <= 6 && vz <= 6 && vy >= 1 && vy <= 8) {
            if (vy == 1) return state(vx == vz || vx + vz <= 2 ? Content.RUNE : Content.RINGSTONE);
            if (vx == 5 && vz == 5) return state(vy == 7 ? Content.GLASS : vy == 8 ? Content.SHARDS : Content.RINGSTONE);
            return null;
        }
        // great ring, facing the arrival point
        double dx = x - LX, dy = y - LY, dz = z - LZ;
        double q = Math.sqrt(dx * dx + dy * dy) - 44;
        if (q * q + dz * dz <= 30) {
            boolean lit = Math.floorMod((int) Math.round(Math.atan2(dy, dx) * 24), 12) == 0;
            return state(lit ? Content.RUNE : Content.RINGSTONE);
        }
        double core = dx * dx + dy * dy + dz * dz;
        if (core <= 49) return state(core <= 20 ? Content.RUNE : Content.GLASS);

        // the Keeper's arena, behind the great ring
        double ar = Math.hypot(x, z + 152);
        if (ar <= 15 && vy >= 1 && vy <= 14) {
            if (vy == 1) return state((int) ar % 5 == 4 ? Content.RUNE : Content.RINGSTONE);
            double turn = Math.atan2(z + 152, x) * 8 / (2 * Math.PI);
            if (ar >= 12.5 && ar <= 14.5 && Math.abs(turn - Math.round(turn)) < 0.09 && vy <= 9)
                return state(vy == 9 ? Content.RUNE : Content.RINGSTONE);
            return null;
        }

        // one of each structure close to arrival
        if (near(x, z, -40, -28)) return shrine(x + 40, vy, z + 28);
        if (near(x, z, 42, -52)) return spire(x - 42, vy, z + 52);
        if (near(x, z, 38, 22)) return ruin(x - 38, vy, z - 22);

        int cell = 56;
        int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
        long h = (cx * 341873128712L) ^ (cz * 132897987541L) ^ 0x5DEECE66DL;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        int ox = cx * cell + cell / 2, oz = cz * cell + cell / 2;
        boolean open = !(Math.abs(ox) < 75 && oz < 50 && oz > -190);
        if (open) {
            int kind = (int) Math.floorMod(h >>> 40, 6L);
            if (kind == 0 && near(x, z, ox, oz)) return shrine(x - ox, vy, z - oz);
            if (kind == 1 && near(x, z, ox, oz)) return spire(x - ox, vy, z - oz);
            if (kind == 2 && near(x, z, ox, oz)) return ruin(x - ox, vy, z - oz);
            if (kind >= 3) {
                BlockState ring = smallRing(x - ox, y, z - oz, h);
                if (ring != null) return ring;
            }
        }

        // dunes, kept flat around arrival, vault and arena
        if (Math.abs(x) < 24 && z < 24 && z > -170) return null;
        double height = 3 * (Math.sin(x / 19.0 + Math.sin(z / 31.0) * 2) + Math.sin(z / 13.0) * 0.6);
        if (vy <= height) return state(Content.SAND);
        // sunshard clusters sit on top of the sand
        long n = (x * 73428767L) ^ (z * 912931L);
        n ^= n >>> 13; n *= 0x5851F42D4C957F2DL; n ^= n >>> 31;
        int top = Math.max(0, (int) Math.floor(height));
        if (Math.floorMod(n, 420L) == 0 && vy > top && vy <= top + 1 + Math.floorMod(n >>> 20, 2L))
            return state(Content.SHARDS);
        return null;
    }

    private static boolean near(int x, int z, int ox, int oz) {
        return Math.abs(x - ox) <= 10 && Math.abs(z - oz) <= 10;
    }

    /** Domed pavilion on eight pillars with an urn inside. */
    private static BlockState shrine(int x, int y, int z) {
        double r = Math.hypot(x, z);
        if (y == 1) return r <= 8 ? state(r > 6.5 ? Content.RUNE : Content.RINGSTONE) : null;
        if (y == 2 && x == 0 && z == 0) return state(Content.URN);
        double turn = Math.atan2(z, x) * 8 / (2 * Math.PI);
        if (y >= 2 && y <= 6 && r >= 5.5 && r <= 7 && Math.abs(turn - Math.round(turn)) < 0.1) return state(Content.RINGSTONE);
        double dome = Math.sqrt(x * x + (y - 6.0) * (y - 6.0) * 1.8 + z * z);
        if (y >= 7 && dome <= 7.5 && dome > 6.2) return state(Content.GLASS);
        return y == 12 && x == 0 && z == 0 ? state(Content.SHARDS) : null;
    }

    /** Hollow tower with a spiral ramp, an urn on top and a halo above it. */
    private static BlockState spire(int x, int y, int z) {
        double r = Math.hypot(x, z);
        if (y >= 1 && y <= 24) {
            if (r > 3.5 && r <= 4.8) {
                if (x == 0 && z > 0 && y <= 4) return null;       // doorway
                return state(y % 8 == 0 ? Content.RUNE : Content.RINGSTONE);
            }
            if (r <= 3.5) {
                int step = (int) Math.floor((Math.atan2(z, x) + Math.PI) / (2 * Math.PI) * 8);
                if (y > 1 && Math.floorMod(y - 2 - step, 8) == 0 && r >= 1) return state(Content.SAND);
                return r < 1 ? state(Content.RINGSTONE) : null;
            }
        }
        if (y == 25 && x == 0 && z == 0) return state(Content.URN);
        double halo = Math.sqrt(x * x + (y - 30.0) * (y - 30.0)) - 6;
        return halo * halo + z * z <= 1.2 ? state(Content.RUNE) : null;
    }

    /** A fallen ring, half sunk in the sand, with crystals growing inside. */
    private static BlockState ruin(int x, int y, int z) {
        double r = Math.hypot(x, z) - 8;
        double tilt = x * 0.3;
        if (r * r + (y - 2 - tilt) * (y - 2 - tilt) <= 3.2) return state(Content.RINGSTONE);
        if (y == 1 && x == 0 && z == 0) return state(Content.URN);
        int h = Math.floorMod(x * 31 + z * 17, 23);
        return Math.hypot(x, z) < 6 && h < 2 && y >= 1 && y <= 2 + h ? state(Content.SHARDS) : null;
    }

    private static BlockState smallRing(int x, int y, int z, long h) {
        int r = 9 + (int) Math.floorMod(h, 13L);
        double dy = y - (GROUND + r / 2 + (int) Math.floorMod(h >>> 8, (long) r));
        double a = Math.floorMod(h >>> 16, 180L) * Math.PI / 180;
        double u = x * Math.cos(a) + z * Math.sin(a);
        double w = -x * Math.sin(a) + z * Math.cos(a);
        double q = Math.sqrt(u * u + dy * dy) - r;
        if (q * q + w * w > 6.5) return null;
        return state(y % 9 == 0 ? Content.RUNE : Content.RINGSTONE);
    }

    private static BlockState state(Block block) {
        return block.defaultBlockState();
    }
}
