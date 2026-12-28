package sandmaw;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/** The blue oasis liquid. */
public abstract class Nectar extends FlowingFluid {
    @Override public Fluid getFlowing() { return Content.FLOWING_NECTAR; }
    @Override public Fluid getSource() { return Content.NECTAR; }
    @Override public Item getBucket() { return Content.NECTAR_BUCKET; }
    @Override public boolean isSame(Fluid f) { return f == Content.NECTAR || f == Content.FLOWING_NECTAR; }
    @Override protected boolean canConvertToSource(ServerLevel level) { return false; }
    @Override protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {}
    @Override protected int getSlopeFindDistance(LevelReader level) { return 3; }
    @Override protected int getDropOff(LevelReader level) { return 2; }
    @Override public int getTickDelay(LevelReader level) { return 12; }
    @Override protected float getExplosionResistance() { return 100f; }

    @Override protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction dir) {
        return dir == Direction.DOWN && !isSame(other);
    }

    @Override protected BlockState createLegacyBlock(FluidState state) {
        return Content.NECTAR_BLOCK.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    public static final class Still extends Nectar {
        @Override public boolean isSource(FluidState state) { return true; }
        @Override public int getAmount(FluidState state) { return 8; }
    }

    public static final class Flowing extends Nectar {
        @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }
        @Override public boolean isSource(FluidState state) { return false; }
        @Override public int getAmount(FluidState state) { return state.getValue(LEVEL); }
    }
}
