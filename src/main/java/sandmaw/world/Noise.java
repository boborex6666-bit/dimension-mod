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

    static final int SEA = 0, EMBER = 1, BONE = 2, OASIS = 3;

    static int biome(int x, int z) {
        double wet = at(x / 140.0, z / 140.0, 3);
        // one oasis is guaranteed near the middle of the world
        if (wet > 0.76 || Math.hypot(x - 90, z - 90) < 40) return OASIS;
        double heat = at(x / 320.0, z / 320.0, 7);
        return heat > 0.62 ? EMBER : heat < 0.36 ? BONE : SEA;
    }
}
