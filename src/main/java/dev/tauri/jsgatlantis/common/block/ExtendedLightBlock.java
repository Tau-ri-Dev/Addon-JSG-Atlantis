package dev.tauri.jsgatlantis.common.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class ExtendedLightBlock extends LightBlock {
    public ExtendedLightBlock(Properties properties) {
        super(properties);
    }

    public abstract List<Direction.Axis> getPowerExtendAxes(BlockState state, LevelReader level, BlockPos pos);

    @Override
    protected boolean shouldBeLit(BlockState state, LevelReader level, BlockPos pos) {
        if (super.shouldBeLit(state, level, pos)) return true;
        var axes = getPowerExtendAxes(state, level, pos);
        for (var axis : axes) {
            for (var dir : Direction.AxisDirection.values()) {
                var relative = pos.relative(Direction.fromAxisAndDirection(axis, dir));
                var relativeState = level.getBlockState(relative);
                if (isSameLightAndLit(relativeState)) return true;
            }
        }
        return false;
    }
}
