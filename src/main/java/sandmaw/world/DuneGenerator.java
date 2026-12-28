package sandmaw.world;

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
import net.minecraft.world.level.block.Block;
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

    static int height(int x, int z) {
        double wet = Noise.at(x / 140.0, z / 140.0, 3);
        double oasis = Math.max(Math.min(1, (wet - 0.68) / 0.08), Math.min(1, (56 - Math.hypot(x - 90, z - 90)) / 16));
        oasis = Math.max(0, oasis);
        double ridge = 1 - Math.abs(Noise.at(x / 70.0 + Noise.at(z / 90.0, x / 90.0, 5), z / 38.0, 11) * 2 - 1);
        double dunes = ridge * ridge * 11 + Noise.at(x / 160.0, z / 160.0, 13) * 9 + Noise.at(x / 17.0, z / 17.0, 17) * 1.5;
        if (Noise.biome(x, z) == Noise.BONE) dunes *= 0.45;
        return FLOOR + (int) (dunes * (1 - oasis) + 4 * oasis);
    }

    /** Fills one column; calls set for every non-air block. */
    private interface Column { void set(int y, BlockState state); }

    private static void column(int x, int z, Column out) {
        int top = height(x, z);
        int biome = Noise.biome(x, z);
        out.set(0, Blocks.BEDROCK.defaultBlockState());
        for (int y = 1; y < top - 6; y++) out.set(y, Blocks.STONE.defaultBlockState());
        for (int y = Math.max(1, top - 6); y < top - 2; y++) out.set(y, Content.DUNE_STONE.defaultBlockState());
        Block surface = biome == Noise.EMBER ? Content.EMBER_SAND : biome == Noise.BONE ? Content.BONE_SAND
                : biome == Noise.OASIS ? Blocks.GRASS_BLOCK : Content.DUNE_SAND;
        boolean pool = biome == Noise.OASIS && top == FLOOR + 4 && Noise.at(x / 11.0, z / 11.0, 23) > 0.56;
        out.set(top - 2, Content.DUNE_STONE.defaultBlockState());
        out.set(top - 1, pool ? Content.NECTAR_BLOCK.defaultBlockState() : surface.defaultBlockState());

        if (biome == Noise.OASIS && !pool) palm(x, z, top, out);
        // giant ribcages half buried in the bone flats
        if (biome == Noise.BONE) {
            int cx = Math.floorMod(x, 96) - 48, cz = Math.floorMod(z, 96) - 48;
            if (Math.abs(cz) <= 20 && Math.floorMod(cz, 8) == 0) {
                double r = Math.abs(cx);
                if (r <= 9) out.set(top + (int) Math.round(Math.sqrt(81 - r * r)) - 1, Content.WORM_BONE.defaultBlockState());
                if (r == 9) for (int y = top; y < top + 3; y++) out.set(y, Content.WORM_BONE.defaultBlockState());
            }
        }
    }

    /** One palm per 9x9 cell, at a shuffled spot; leaves spread two blocks. */
    private static void palm(int x, int z, int top, Column out) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int tx = x + dx, tz = z + dz;
            int cx = Math.floorDiv(tx, 9), cz = Math.floorDiv(tz, 9);
            if (Noise.roll(cx, cz, 29, 3) != 0) continue;
            if (tx != cx * 9 + 2 + Noise.roll(cx, cz, 31, 5) || tz != cz * 9 + 2 + Noise.roll(cx, cz, 37, 5)) continue;
            int crown = height(tx, tz) + 6;
            if (dx == 0 && dz == 0) for (int y = top; y < crown; y++) out.set(y, Content.PALM_LOG.defaultBlockState());
            int far = Math.abs(dx) + Math.abs(dz);
            if (far == 0 || dx == 0 || dz == 0 || far == 2)
                out.set(far > 2 ? crown - 1 : crown, Content.PALM_LEAVES.defaultBlockState());
        }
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
        BlockState[] states = new BlockState[128];
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        column(x, z, (y, state) -> { if (y < states.length) states[y] = state; });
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
