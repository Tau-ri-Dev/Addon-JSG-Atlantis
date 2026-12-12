package dev.tauri.jsgatlantis.common.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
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
        var prevPoses = new ArrayList<BlockPos>();
        prevPoses.add(pos);
        return traverseLitSource(state, level, pos, prevPoses);
    }

    protected boolean traverseLitSource(BlockState currentState, LevelReader level, BlockPos currentPos, ArrayList<BlockPos> prevPoses) {
        var axes = getPowerExtendAxes(currentState, level, currentPos);
        for (var axis : axes) {
            for (var dir : Direction.AxisDirection.values()) {
                var relative = currentPos.relative(Direction.fromAxisAndDirection(axis, dir));
                if (prevPoses.contains(relative)) continue;
                prevPoses.add(relative);
                var relativeState = level.getBlockState(relative);
                if (!isSameLightAndLit(relativeState)) continue;
                if (super.shouldBeLit(relativeState, level, relative)) return true;
                if (traverseLitSource(relativeState, level, relative, prevPoses)) return true;
            }
        }
        return false;
    }
}
