package sandmaw.world;

/** Small deterministic value noise shared by the biomes and the terrain. */
final class Noise {
    private static double hash(int x, int z, int salt) {
        long h = x * 341873128712L + z * 132897987541L + salt * 42317861L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535.0;
    }

    static int roll(int x, int z, int salt, int bound) { return (int) (hash(x, z, salt) * 65535) % bound; }

    static double at(double x, double z, int salt) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(x0, z0, salt) * (1 - fx) + hash(x0 + 1, z0, salt) * fx;
        double b = hash(x0, z0 + 1, salt) * (1 - fx) + hash(x0 + 1, z0 + 1, salt) * fx;
        return a * (1 - fz) + b * fz;
    }

    static double ramp(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }

    static final int SEA = 0, EMBER = 1, BONE = 2, OASIS = 3;

    /** 0 to 1: how much of an oasis this spot is. One is guaranteed near the middle of the world. */
    static double wet(int x, int z) {
        double wild = (at(x / 140.0, z / 140.0, 3) - 0.70) / 0.09;
        double home = (52 - Math.hypot(x - 90, z - 90)) / 18;
        return ramp(Math.max(wild, home));
    }

    static double heat(int x, int z) { return at(x / 300.0, z / 300.0, 7) * 0.85 + at(x / 90.0, z / 90.0, 9) * 0.15; }

    static int biome(int x, int z) {
        if (wet(x, z) > 0.45) return OASIS;
        double heat = heat(x, z);
        return heat > 0.60 ? EMBER : heat < 0.39 ? BONE : SEA;
    }

    /** The biome used for surface blocks, with its borders broken up so they mix. */
    static int ground(int x, int z) {
        return biome(x + (int) ((at(x / 7.0, z / 7.0, 41) - 0.5) * 18), z + (int) ((at(x / 7.0, z / 7.0, 43) - 0.5) * 18));
    }
}
