package sandmaw.world;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import sandmaw.Content;
import sandmaw.Sandmaw;

/** The Worm Temple: an 81-wide stepped pyramid ringed by colossal fangs, with the altar at its heart. */
public class Temple extends Structure {
    public static final MapCodec<Temple> CODEC = simpleCodec(Temple::new);
    public static StructureType<Temple> TYPE;
    public static StructurePieceType PIECE;
    private static final int R = 40;

    public Temple(StructureSettings settings) { super(settings); }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Sandmaw.id("worm_temple"), () -> CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Sandmaw.id("worm_temple"),
                (StructurePieceType.ContextlessType) Piece::new);
    }

    @Override public StructureType<?> type() { return TYPE; }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> {
            int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
            int y = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), context.randomState());
            builder.addPiece(new Piece(x, y, z));
        });
    }

    public static class Piece extends StructurePiece {
        private final int cx, cy, cz;

        Piece(int x, int y, int z) {
            super(PIECE, 0, new BoundingBox(x - R, y - 8, z - R, x + R, y + 40, z + R));
            cx = x; cy = y; cz = z;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            cx = tag.getIntOr("CX", 0); cy = tag.getIntOr("CY", 0); cz = tag.getIntOr("CZ", 0);
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putInt("CX", cx); tag.putInt("CY", cy); tag.putInt("CZ", cz);
        }

        @Override public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = Math.max(box.minX(), cx - R); x <= Math.min(box.maxX(), cx + R); x++)
                for (int z = Math.max(box.minZ(), cz - R); z <= Math.min(box.maxZ(), cz + R); z++)
                    for (int y = -8; y <= 40; y++) {
                        BlockState state = block(x - cx, y, z - cz);
                        if (state != null) level.setBlock(pos.set(x, cy + y, z), state, 2);
                    }
        }

        /** The block at an offset from the temple's centre, or null to leave the world alone. */
        static BlockState block(int x, int y, int z) {
            int ax = Math.abs(x), az = Math.abs(z), ring = Math.max(ax, az);
            BlockState brick = Content.TEMPLE_BRICK.defaultBlockState();
            BlockState glyph = Content.TEMPLE_GLYPH.defaultBlockState();
            BlockState lamp = Content.TEMPLE_LAMP.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            if (y <= 0) return y == 0 && ring % 8 == 0 ? glyph : brick;

            // eight colossal fangs around the plaza, curving inward
            int lean = y * y / 90;
            for (int[] f : new int[][] {{34, 34}, {34, -34}, {-34, 34}, {-34, -34}, {36, 12}, {-36, 12}, {36, -12}, {-36, -12}}) {
                int px = f[0] - Integer.signum(f[0]) * lean, pz = f[1];
                int thick = 3 - y / 10;
                if (y < 32 && Math.abs(x - px) <= thick && Math.abs(z - pz) <= thick) return Content.WORM_BONE.defaultBlockState();
            }

            boolean door = (ax <= 3 && y <= 7) || (az <= 3 && y <= 7);
            int half = 27 - (y - 1) / 2 * 2;   // stepped sides
            // great hall
            if (y <= 16 && ring <= 17) {
                if (ax % 8 == 6 && az % 8 == 6) return y % 5 == 3 ? lamp : glyph;
                if (y == 1 && ring <= 3) {
                    if (ring == 0) return Content.ALTAR.defaultBlockState();
                    return ring == 3 ? glyph : air;
                }
                return air;
            }
            if (y <= 26 && ring <= half) {
                if (door && ring > 17) return air;
                if (ring == half && y % 6 == 0) return glyph;
                if (y == 17 && ring <= 17 && ax % 6 == 0 && az % 6 == 0) return lamp;
                return brick;
            }
            if (y == 27 && ring == 0) return lamp;
            return y <= 30 && ring <= 30 ? air : null;
        }
    }
}
