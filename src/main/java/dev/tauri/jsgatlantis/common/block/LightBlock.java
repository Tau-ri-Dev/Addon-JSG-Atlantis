package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgcore.common.block.JSGBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class LightBlock extends JSGBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public LightBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return true;
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader levelReader, BlockPos pos, BlockPos neighbor) {
        if (!state.is(this)) return;
        if (!(levelReader instanceof Level level)) return;
        var lit = shouldBeLit(state, level, pos);
        if (lit != state.getOptionalValue(LIT).orElse(false))
            level.setBlock(pos, state.setValue(LIT, lit), 3);
    }

    protected boolean shouldBeLit(BlockState state, LevelReader level, BlockPos pos) {
        if (!state.is(this)) return false;
        return level.getBestNeighborSignal(pos) > 0;
    }

    public boolean isSameLightAndLit(BlockState state) {
        if (!state.is(this)) return false;
        return isLightAndLit(state);
    }

    public static boolean isLightAndLit(BlockState state) {
        if (!(state.getBlock() instanceof LightBlock)) return false;
        if (!state.hasProperty(LIT)) return false;
        return state.getOptionalValue(LIT).orElse(false);
    }
}
