package sandmaw.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** Dune sea, ember wastes, bone flats, oasis - in that order. */
public class DuneBiomes extends BiomeSource {
    public static final MapCodec<DuneBiomes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.listOf().fieldOf("biomes").forGetter(s -> s.biomes)).apply(i, DuneBiomes::new));
    private final List<Holder<Biome>> biomes;

    public DuneBiomes(List<Holder<Biome>> biomes) { this.biomes = biomes; }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() { return biomes.stream(); }

    @Override public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        return biomes.get(Noise.biome(x * 4, z * 4));
    }
}
