package amberreach;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** The terrain is a pure function of position, so chunks always agree with each other. */
public final class Shape {
    static final int GROUND = 63;           // top block of the flat base
    static final int MIN_Y = GROUND + 1;
    static final int MAX_Y = GROUND + 90;
    static final int LX = 0, LY = GROUND + 40, LZ = -96;   // great ring centre

    private static final Block[] BANDS = {
        Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA,
        Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA
    };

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
            if (vy == 1) return Blocks.CUT_SANDSTONE.defaultBlockState();
            if (vx == 5 && vz == 5 && vy <= 6) return Blocks.CHISELED_SANDSTONE.defaultBlockState();
            if (vx == 5 && vz == 5 && vy == 7) return Blocks.SEA_LANTERN.defaultBlockState();
            return null;
        }
        // great ring, facing the arrival point
        double dx = x - LX, dy = y - LY, dz = z - LZ;
        double q = Math.sqrt(dx * dx + dy * dy) - 44;
        if (q * q + dz * dz <= 30) {
            if (Math.floorMod((int) Math.round(Math.atan2(dy, dx) * 24), 12) == 0)
                return Blocks.OCHRE_FROGLIGHT.defaultBlockState();
            return band(y);
        }
        double core = dx * dx + dy * dy + dz * dz;
        if (core <= 49) return (core <= 20 ? Blocks.SHROOMLIGHT : Blocks.ORANGE_STAINED_GLASS).defaultBlockState();

        BlockState small = smallRing(x, y, z);
        if (small != null) return small;

        // dunes, kept flat around arrival and vault
        if (Math.abs(x) < 24 && z < 24 && z > -120) return null;
        double h = 3 * (Math.sin(x / 19.0 + Math.sin(z / 31.0) * 2) + Math.sin(z / 13.0) * 0.6);
        return y - GROUND <= h ? Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState() : null;
    }

    private static BlockState smallRing(int x, int y, int z) {
        int cell = 56;
        int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
        long h = (cx * 341873128712L) ^ (cz * 132897987541L) ^ 0x5DEECE66DL;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        int ox = cx * cell + cell / 2, oz = cz * cell + cell / 2;
        if (Math.abs(ox) < 70 && oz < 40 && oz > -150) return null;
        int r = 9 + (int) Math.floorMod(h, 13L);           // at most 21, stays inside its cell
        int oy = GROUND + r / 2 + (int) Math.floorMod(h >>> 8, (long) r);
        double dx = x - ox, dy = y - oy, dz = z - oz;
        double a = Math.floorMod(h >>> 16, 180L) * Math.PI / 180;
        double u = dx * Math.cos(a) + dz * Math.sin(a);    // in the ring's plane
        double w = -dx * Math.sin(a) + dz * Math.cos(a);   // out of it
        double q = Math.sqrt(u * u + dy * dy) - r;
        return q * q + w * w <= 6.5 ? band(y) : null;
    }

    private static BlockState band(int y) {
        return BANDS[Math.floorMod(y / 3, BANDS.length)].defaultBlockState();
    }
}
