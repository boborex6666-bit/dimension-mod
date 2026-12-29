package sandmaw;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sandmaw.entity.SandWorm;

/** Blocks with behaviour of their own. */
public final class Decor {
    /** A small plant: needs something under it, and you walk through it. */
    public static final class Plant extends Block {
        public Plant(Properties p) { super(p); }
        @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }
        @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
            return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(3, 0, 3, 13, 13, 13);
        }
    }

    public static final class Pole extends Block {
        public Pole(Properties p) { super(p); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(6, 0, 6, 10, 16, 10);
        }
    }

    /**
     * Cloth. Each corner hangs lower the further it is from anything solid, so a sheet strung
     * between posts droops in the middle. Too far from support and it drops like sand.
     */
    public static final class Tarp extends Block {
        public static final IntegerProperty NW = IntegerProperty.create("nw", 0, 3), NE = IntegerProperty.create("ne", 0, 3),
                SW = IntegerProperty.create("sw", 0, 3), SE = IntegerProperty.create("se", 0, 3);
        public static final IntegerProperty REACH = IntegerProperty.create("reach", 0, 7);
        public static final BooleanProperty FLOOR = BlockStateProperties.BOTTOM;
        private static final int MAX = 6;
        private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

        public Tarp(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(NW, 0).setValue(NE, 0).setValue(SW, 0).setValue(SE, 0)
                    .setValue(REACH, 0).setValue(FLOOR, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(NW, NE, SW, SE, REACH, FLOOR);
        }

        /** Height of the sheet at one corner, in sixteenths. */
        private static double height(BlockState state, IntegerProperty corner) {
            return state.getValue(FLOOR) ? 1 : 14 - 3.5 * state.getValue(corner);
        }

        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes.computeIfAbsent(state, s -> {
                VoxelShape out = Shapes.empty();
                IntegerProperty[] corners = {NW, NE, SW, SE};
                for (int i = 0; i < 4; i++) {
                    double h = height(s, corners[i]);
                    int x = i % 2 * 8, z = i / 2 * 8;
                    out = Shapes.or(out, Block.box(x, Math.max(0, h - 1.5), z, x + 8, h, z + 8));
                }
                return out;
            });
        }

        private static boolean solid(LevelReader level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return !(state.getBlock() instanceof Tarp) && !state.getCollisionShape(level, pos).isEmpty();
        }

        private static boolean grounded(LevelReader level, BlockPos pos) {
            BlockState below = level.getBlockState(pos.below());
            return below.isFaceSturdy(level, pos.below(), Direction.UP);
        }

        /** What the sheet should look like here, or REACH 7 if nothing holds it. */
        private BlockState settle(Level level, BlockPos pos) {
            boolean floor = grounded(level, pos);
            int reach = floor || solid(level, pos.below()) ? 0 : MAX + 1;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos at = pos.relative(d);
                if (solid(level, at)) reach = 0;
                BlockState other = level.getBlockState(at);
                if (other.getBlock() == this) reach = Math.min(reach, other.getValue(REACH) + 1);
            }
            BlockState state = defaultBlockState().setValue(REACH, Math.min(7, reach)).setValue(FLOOR, floor);
            IntegerProperty[] corners = {NW, NE, SW, SE};
            for (int i = 0; i < 4; i++) {
                int dx = i % 2 == 0 ? -1 : 1, dz = i / 2 == 0 ? -1 : 1;
                int nearest = reach;
                boolean pinned = false;
                for (BlockPos at : new BlockPos[] {pos.offset(dx, 0, 0), pos.offset(0, 0, dz), pos.offset(dx, 0, dz)}) {
                    BlockState other = level.getBlockState(at);
                    if (solid(level, at) || other.getBlock() == this && other.getValue(FLOOR)) pinned = true;
                    else if (other.getBlock() == this) nearest = Math.min(nearest, other.getValue(REACH));
                }
                state = state.setValue(corners[i], pinned || floor ? 0 : Math.min(3, nearest + 1));
            }
            return state;
        }

        private void wake(Level level, BlockPos pos) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos at = pos.offset(dx, 0, dz);
                if (level.getBlockState(at).getBlock() == this) level.scheduleTick(at, this, 1);
            }
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
            if (old.getBlock() != this) wake(level, pos);
        }

        @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                Orientation orientation, boolean moved) {
            level.scheduleTick(pos, this, 1);
        }

        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            BlockState next = settle(level, pos);
            if (next.getValue(REACH) > MAX) {
                if (level.getBlockState(pos.below()).canBeReplaced()) FallingBlockEntity.fall(level, pos, defaultBlockState());
                else level.destroyBlock(pos, true);
                wake(level, pos);
            } else if (next != state) {
                level.setBlock(pos, next, 3);
                wake(level, pos);
            }
        }

        @Override public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {}

        @Override public void updateEntityMovementAfterFallOn(BlockGetter level, Entity entity) {
            Vec3 v = entity.getDeltaMovement();
            if (entity.isSuppressingBounce() || v.y > -0.25) super.updateEntityMovementAfterFallOn(level, entity);
            else entity.setDeltaMovement(v.x, -v.y * 0.8, v.z);
        }
    }

    /** A small thumper on the ground: wild worms go to it instead of you, then you pick it up again. */
    public static final class Lure extends Block {
        public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 20);
        public Lure(Properties p) { super(p); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(3, 0, 3, 13, 12, 13);
        }
        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
            if (old.getBlock() != this) level.scheduleTick(pos, this, 20);
        }
        @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            int age = state.getValue(AGE);
            if (age >= 20) {
                level.destroyBlock(pos, true);
                return;
            }
            for (SandWorm worm : level.getEntitiesOfClass(SandWorm.class, new net.minecraft.world.phys.AABB(pos).inflate(56), w -> true))
                worm.lure(pos, 30);
            level.playSound(null, pos, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.BLOCKS, 2f, 0.6f);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 8, 0.8, 0.1, 0.8, 0.01);
            level.setBlock(pos, state.setValue(AGE, age + 1), 2);
            level.scheduleTick(pos, this, 20);
        }
    }
}
