package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgcore.common.block.JSGBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("deprecation")
public abstract class LightBlock extends JSGBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public LightBlock(Properties properties) {
        super(properties.isRedstoneConductor((BlockState state, BlockGetter getter, BlockPos pos) -> true));
        registerDefaultState(defaultBlockState()
                .setValue(LIT, false)
                .setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getOptionalValue(LIT).orElse(false) ? 15 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
        builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public void setPlacedBy(Level pLevel, BlockPos pPos, BlockState pState, @Nullable LivingEntity pPlacer, ItemStack pStack) {
        super.setPlacedBy(pLevel, pPos, pState, pPlacer, pStack);
        updateSelf(pState, pLevel, pPos);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighbor, boolean moving) {
        var neighborState = level.getBlockState(neighbor);
        if (isSameLight(neighborState)) {
            if (neighborState.getOptionalValue(LIT).orElse(false).equals(state.getOptionalValue(LIT).orElse(false)))
                return;
        }
        updateSelf(state, level, pos);
    }

    public void updateSelf(BlockState state, Level level, BlockPos pos) {
        if (!isSameLight(state)) return;
        var lit = shouldBeLit(state, level, pos);
        if (lit != state.getOptionalValue(LIT).orElse(false))
            level.setBlock(pos, state.setValue(LIT, lit), 3);
    }

    protected boolean shouldBeLit(BlockState state, LevelReader level, BlockPos pos) {
        if (!isSameLight(state)) return false;
        return level.getBestNeighborSignal(pos) > 0;
    }

    public boolean isSameLight(BlockState state) {
        return state.is(this);
    }

    public boolean isSameLightAndLit(BlockState state) {
        if (!isSameLight(state)) return false;
        return isLightAndLit(state);
    }

    public static boolean isLightAndLit(BlockState state) {
        if (!(state.getBlock() instanceof LightBlock)) return false;
        if (!state.hasProperty(LIT)) return false;
        return state.getOptionalValue(LIT).orElse(false);
    }
}
