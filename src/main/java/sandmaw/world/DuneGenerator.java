package sandmaw.world;

import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.core.Direction;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import sandmaw.Content;

public class DuneGenerator extends ChunkGenerator {
    public static final MapCodec<DuneGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, DuneGenerator::new));
    private static final int FLOOR = 64;

    public DuneGenerator(BiomeSource source) { super(source); }

    /** Long dunes with a gentle windward side and a steep lee side. */
    private static double dunes(int x, int z) {
        double warp = Noise.at(x / 60.0, z / 60.0, 5) * 34 + Noise.at(x / 140.0, z / 90.0, 6) * 60;
        double t = ((x + warp + z * 0.25) / 52.0) % 1.0;
        if (t < 0) t += 1;
        double profile = t < 0.74 ? Noise.ramp(t / 0.74) : Noise.ramp((1 - t) / 0.26);
        return profile * (3 + 13 * Noise.at(x / 110.0, z / 70.0, 11));
    }

    /** Flat-topped terraces in the ember wastes. */
    private static int mesa(int x, int z) {
        double n = Noise.at(x / 48.0, z / 48.0, 51) * 0.85 + Noise.at(x / 13.0, z / 13.0, 53) * 0.15;
        double hot = Noise.ramp((Noise.heat(x, z) - 0.60) / 0.05);
        return (int) (Math.max(0, Math.min(3, Math.floor((n - 0.56) * 16) + 1)) * 6 * hot);
    }

    static int height(int x, int z) {
        double heat = Noise.heat(x, z);
        double ember = Noise.ramp((heat - 0.57) / 0.07), bone = Noise.ramp((0.42 - heat) / 0.07), wet = Noise.wet(x, z);
        double flat = Math.max(ember * 0.85, bone * 0.9);
        double h = dunes(x, z) * (1 - flat) + Noise.at(x / 150.0, z / 150.0, 13) * 8 + Noise.at(x / 19.0, z / 19.0, 17) * 1.6;
        h = h * (1 - wet) + 5 * wet;
        return FLOOR + (int) h + (int) (mesa(x, z) * (1 - wet));
    }

    private interface Column { void set(int y, BlockState state); }

    private static BlockState strata(int y, int x, int z) {
        int band = Math.floorMod(y + (int) (Noise.at(x / 30.0, z / 30.0, 61) * 3), 11);
        return (switch (band) {
            case 0, 1 -> Content.EMBER_STONE;
            case 3 -> Blocks.ORANGE_TERRACOTTA;
            case 4, 8 -> Blocks.RED_TERRACOTTA;
            case 6 -> Content.DUNE_STONE;
            case 9 -> Blocks.BROWN_TERRACOTTA;
            default -> Blocks.TERRACOTTA;
        }).defaultBlockState();
    }

    private static double pool(int x, int z) { return Noise.at(x / 15.0, z / 15.0, 23) + (Noise.at(x / 5.0, z / 5.0, 24) - 0.5) * 0.12; }

    private static void column(int x, int z, Column out) {
        int top = height(x, z), biome = Noise.ground(x, z);
        out.set(0, Blocks.BEDROCK.defaultBlockState());
        for (int y = 1; y < top - 6; y++) out.set(y, Blocks.STONE.defaultBlockState());
        boolean layered = biome == Noise.EMBER;
        for (int y = Math.max(1, top - (layered ? 26 : 6)); y < top - 1; y++)
            out.set(y, layered ? strata(y, x, z) : Content.DUNE_STONE.defaultBlockState());

        BlockState surface;
        double water = biome == Noise.OASIS && top <= FLOOR + 6 ? pool(x, z) : 0;
        if (biome == Noise.EMBER) {
            boolean crack = Math.abs(Noise.at(x / 17.0, z / 17.0, 63) - 0.5) < 0.012 && mesa(x, z) == 0;
            surface = crack ? Blocks.MAGMA_BLOCK.defaultBlockState()
                    : mesa(x, z) > 0 && Noise.at(x / 8.0, z / 8.0, 65) > 0.45 ? strata(top - 1, x, z)
                    : Content.EMBER_SAND.defaultBlockState();
        } else if (biome == Noise.BONE) {
            surface = (Noise.at(x / 13.0, z / 13.0, 67) > 0.55 ? Content.CRACKED_EARTH : Content.BONE_SAND).defaultBlockState();
        } else if (biome == Noise.OASIS) {
            surface = water > 0.50 ? Content.DUNE_SAND.defaultBlockState()
                    : Noise.at(x / 6.0, z / 6.0, 69) > 0.62 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        } else {
            surface = Content.DUNE_SAND.defaultBlockState();
        }

        boolean wet = water > 0.57 && top == FLOOR + 5;
        if (wet) {
            out.set(top - 3, Content.DUNE_SAND.defaultBlockState());
            out.set(top - 2, water > 0.66 ? Content.NECTAR_BLOCK.defaultBlockState() : Content.DUNE_SAND.defaultBlockState());
            out.set(top - 1, Content.NECTAR_BLOCK.defaultBlockState());
        } else {
            out.set(top - 1, surface);
            scatter(x, z, top, biome, water, out);
        }

        if (biome == Noise.OASIS) palms(x, z, top, out);
        else if (biome == Noise.BONE) skeletons(x, z, out);
        else if (biome == Noise.EMBER) spires(x, z, out);
        else { ruins(x, z, out); arches(x, z, out); }
    }

    /** Single blocks of ground cover. */
    private static void scatter(int x, int z, int top, int biome, double water, Column out) {
        int roll = Noise.roll(x, z, 71, 1000);
        BlockState plant = null;
        if (biome == Noise.OASIS) {
            if (water > 0.50) plant = roll < 220 ? Content.OASIS_REED.defaultBlockState()
                    : roll < 245 ? Content.NECTAR_CRYSTAL.defaultBlockState() : null;
            else if (Noise.at(x / 6.0, z / 6.0, 69) <= 0.62) plant = roll < 170 ? Blocks.SHORT_GRASS.defaultBlockState()
                    : roll < 200 ? Content.DESERT_BLOOM.defaultBlockState() : roll < 208 ? Blocks.BLUE_ORCHID.defaultBlockState() : null;
        } else if (biome == Noise.SEA) {
            plant = roll < 6 ? Content.DRY_SHRUB.defaultBlockState() : roll < 8 ? Content.SPINE_CACTUS.defaultBlockState()
                    : roll == 8 ? Content.DESERT_BLOOM.defaultBlockState() : null;
        } else if (biome == Noise.EMBER) {
            plant = roll < 10 ? Content.DRY_SHRUB.defaultBlockState() : roll < 17 ? Content.SPINE_CACTUS.defaultBlockState() : null;
            if (Math.abs(Noise.at(x / 17.0, z / 17.0, 63) - 0.5) < 0.03) plant = null;
        } else {
            plant = roll < 14 ? Content.BONE_SPIKE.defaultBlockState() : roll < 20 ? Content.DRY_SHRUB.defaultBlockState() : null;
        }
        if (plant != null) out.set(top, plant);
    }

    /** Palms that lean as they rise, with eight drooping fronds. One per 10x10 cell. */
    private static void palms(int x, int z, int top, Column out) {
        int gx = Math.floorDiv(x, 10), gz = Math.floorDiv(z, 10);
        for (int i = gx - 1; i <= gx + 1; i++) for (int j = gz - 1; j <= gz + 1; j++) {
            if (Noise.roll(i, j, 29, 5) > 2) continue;
            int tx = i * 10 + 2 + Noise.roll(i, j, 31, 6), tz = j * 10 + 2 + Noise.roll(i, j, 37, 6);
            if (Noise.wet(tx, tz) < 0.6 || pool(tx, tz) > 0.55) continue;
            int base = height(tx, tz), tall = 6 + Noise.roll(i, j, 39, 5);
            int lx = Noise.roll(i, j, 45, 3) - 1, lz = Noise.roll(i, j, 47, 3) - 1;
            BlockState log = Content.PALM_LOG.defaultBlockState(), leaf = Content.PALM_LEAVES.defaultBlockState();
            for (int y = 0; y < tall; y++) {
                int bend = (int) Math.round(2.0 * y * y / (tall * tall));
                if (x == tx + lx * bend && z == tz + lz * bend) out.set(base + y, log);
            }
            int cx = tx + lx * 2, cz = tz + lz * 2, crown = base + tall;
            int dx = x - cx, dz = z - cz, far = Math.max(Math.abs(dx), Math.abs(dz));
            if (dx == 0 && dz == 0) { out.set(crown - 1, log); out.set(crown, leaf); out.set(crown + 1, leaf); }
            else if ((dx == 0 || dz == 0) && far <= 4) {
                out.set(crown - (far >= 3 ? far - 2 : 0), leaf);
                if (far == 3) out.set(crown, leaf);
                if (far == 1) out.set(crown + 1, leaf);
            } else if (Math.abs(dx) == Math.abs(dz) && far <= 3) {
                out.set(crown - (far == 3 ? 1 : 0), leaf);
                if (far == 2) out.set(crown - 1, leaf);
            }
        }
    }

    /** Rock spires with a wider cap. */
    private static void spires(int x, int z, Column out) {
        int gx = Math.floorDiv(x, 26), gz = Math.floorDiv(z, 26);
        if (Noise.roll(gx, gz, 73, 5) > 1) return;
        int cx = gx * 26 + 7 + Noise.roll(gx, gz, 75, 12), cz = gz * 26 + 7 + Noise.roll(gx, gz, 77, 12);
        double d = Math.hypot(x - cx, z - cz) + (Noise.at(x / 2.0, z / 2.0, 79) - 0.5) * 1.4;
        if (d > 5 || Noise.biome(cx, cz) != Noise.EMBER) return;
        int base = height(cx, cz), tall = 9 + Noise.roll(gx, gz, 81, 13);
        double width = 2.2 + Noise.roll(gx, gz, 83, 3) * 0.6;
        for (int y = -3; y < tall; y++) {
            double k = Math.max(0, y) / (double) tall;
            double r = k > 0.82 ? width * 0.95 : width * (1.15 - k * 0.75);
            if (d <= r) out.set(base + y, strata(base + y, cx, cz));
        }
    }

    /** A dead giant: spine, curved ribs and a hollow skull. */
    private static void skeletons(int x, int z, Column out) {
        int gx = Math.floorDiv(x, 88), gz = Math.floorDiv(z, 88);
        int cx = gx * 88 + 44, cz = gz * 88 + 44;
        if (Noise.roll(gx, gz, 85, 4) == 0 || Noise.biome(cx, cz) != Noise.BONE) return;
        int dx = x - cx, dz = z - cz, base = height(cx, cz);
        BlockState bone = Content.WORM_BONE.defaultBlockState();
        // each bone lies along its own run, so the cut ends rarely show
        BlockState lengthwise = bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState across = bone.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        if (dz >= -22 && dz <= 18) {
            int big = 11 - Math.abs(dz + 4) / 5;
            if (Math.abs(dx) <= 1) out.set(base + big, lengthwise);   // spine
            int rib = Math.floorMod(dz, 6);
            if (rib <= 1 && Math.abs(dx) <= big && Math.abs(dx) > 1) {
                int y = (int) Math.round(Math.sqrt(big * big - dx * dx));
                int below = Math.abs(dx) < big ? (int) Math.round(Math.sqrt(big * big - (Math.abs(dx) + 1) * (Math.abs(dx) + 1))) : -2;
                for (int k = Math.min(y, below + 1); k <= y; k++) out.set(base + k, Math.abs(dx) < big * 0.7 ? across : bone);
            }
        }
        // the skull, mouth facing south
        int sz = dz - 26;
        double skull = dx * dx / 49.0 + sz * sz / 49.0;
        if (skull <= 1) {
            int high = (int) (8 * Math.sqrt(1 - skull));
            for (int y = 0; y <= high; y++) {
                boolean shell = y >= high - 1 || skull > 0.62;
                boolean mouth = sz > 2 && Math.abs(dx) <= 3 && y <= 4;
                if (shell && !mouth) out.set(base + y, y >= high - 1 ? lengthwise : bone);
                if (mouth && y == 0 && (dx & 1) == 0 && sz >= 5) out.set(base + y, Content.BONE_SPIKE.defaultBlockState());
            }
        }
    }

    /** A ring of broken columns around a carved stone. */
    private static void ruins(int x, int z, Column out) {
        int gx = Math.floorDiv(x, 72), gz = Math.floorDiv(z, 72);
        if (Noise.roll(gx, gz, 87, 3) != 0) return;
        int cx = gx * 72 + 16 + Noise.roll(gx, gz, 89, 40), cz = gz * 72 + 16 + Noise.roll(gx, gz, 91, 40);
        int dx = x - cx, dz = z - cz;
        if (Math.abs(dx) > 8 || Math.abs(dz) > 8 || Noise.biome(cx, cz) != Noise.SEA) return;
        int base = height(cx, cz), here = height(x, z);
        boolean column = (Math.abs(dx) == 7 && (dz == 0 || Math.abs(dz) == 4)) || (Math.abs(dz) == 7 && (dx == 0 || Math.abs(dx) == 4));
        if (column) {
            int tall = 2 + Noise.roll(x, z, 93, 6);
            for (int y = Math.min(here, base) - 2; y < base + tall; y++) out.set(y, Content.DUNE_PILLAR.defaultBlockState());
            if (tall > 5) out.set(base + tall, Content.CARVED_DUNE_STONE.defaultBlockState());
        } else if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
            for (int y = Math.min(here, base) - 2; y < base; y++) out.set(y, Content.DUNE_BRICKS.defaultBlockState());
            if (dx == 0 && dz == 0) {
                out.set(base, Content.CARVED_DUNE_STONE.defaultBlockState());
                out.set(base + 1, Content.NECTAR_LANTERN.defaultBlockState());
            } else if (Noise.roll(x, z, 95, 7) == 0) out.set(base, Content.DUNE_BRICKS.defaultBlockState());
        }
    }

    /** Natural stone arches. */
    private static void arches(int x, int z, Column out) {
        int gx = Math.floorDiv(x, 128), gz = Math.floorDiv(z, 128);
        if (Noise.roll(gx, gz, 97, 3) != 0) return;
        int cx = gx * 128 + 40 + Noise.roll(gx, gz, 99, 48), cz = gz * 128 + 40 + Noise.roll(gx, gz, 101, 48);
        int dx = x - cx, dz = z - cz;
        if (Math.abs(dx) > 17 || Math.abs(dz) > 2 || Noise.biome(cx, cz) != Noise.SEA) return;
        int base = height(cx, cz) - 3;
        double outer = 16 * 16 - dx * dx * 1.0, inner = 11 * 11 - dx * dx * 1.0;
        if (outer < 0) return;
        int from = inner > 0 ? (int) Math.sqrt(inner) : -6;
        for (int y = from; y <= (int) Math.sqrt(outer); y++)
            if (Math.abs(dz) < 2 || Noise.roll(x, z + y, 103, 3) == 0) out.set(base + y, strata(base + y, cx, cz));
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random,
            StructureManager structures, ChunkAccess chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = chunk.getPos().getMinBlockX() + lx, z = chunk.getPos().getMinBlockZ() + lz;
            int fx = lx, fz = lz;
            column(x, z, (y, state) -> {
                chunk.setBlockState(pos.set(x, y, z), state);
                floor.update(fx, y, fz, state);
                surface.update(fx, y, fz, state);
            });
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return height(x, z);
    }

    @Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        BlockState[] states = new BlockState[192];
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        column(x, z, (y, state) -> { if (y >= 0 && y < states.length) states[y] = state; });
        return new NoiseColumn(0, states);
    }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
            StructureManager structures, ChunkAccess chunk) {}
    @Override public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {}
    @Override public void spawnOriginalMobs(WorldGenRegion region) {}
    @Override public int getGenDepth() { return 384; }
    @Override public int getSeaLevel() { return 63; }
    @Override public int getMinY() { return 0; }
    @Override public void addDebugScreenInfo(List<String> lines, RandomState random, BlockPos pos) {}
}
