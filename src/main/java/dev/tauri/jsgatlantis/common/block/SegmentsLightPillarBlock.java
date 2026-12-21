package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.block.util.WrenchRotatable;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class SegmentsLightPillarBlock extends LightPillarBlock implements WrenchRotatable {
    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        // getExistingBlockEntity, because the light engine must not create block entities
        var be = level.getExistingBlockEntity(pos);
        if (be instanceof LightPillarBE lightPillarBE) {
            for (var dir : Direction.values()) {
                var pattern = lightPillarBE.getSidePattern(dir);
                if (pattern != 0)
                    return super.getLightEmission(state, level, pos);
            }
            return 0;
        }
        return super.getLightEmission(state, level, pos);
    }

    public abstract int getSegmentCount();

    @Override
    public void onWrenchUse(BlockState blockState, UseOnContext useOnContext) {
        var level = useOnContext.getLevel();
        var pos = useOnContext.getClickedPos();
        var face = useOnContext.getClickedFace();
        if (face.getAxis() == Direction.Axis.Y) return;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LightPillarBE pillar) {
            pillar.cycleSidePattern(getClickedSide(blockState, useOnContext), getSegmentCount());
            level.getChunkSource().getLightEngine().checkBlock(pos);
        }
    }

    /*
     * Sides are relative to the block: NORTH is the side which the light models face at rotation 0.
     */

    /**
     *
     * @return clockwise angle (seen from above) in degrees by which a north facing model is turned to get to the side
     */
    public static float getSideAngle(Direction side) {
        return side.toYRot() - Direction.NORTH.toYRot();
    }

    /**
     *
     * @return side of the block nearest to the clicked point, with the block rotation taken into account
     */
    protected Direction getClickedSide(BlockState state, UseOnContext context) {
        var offset = context.getClickLocation().subtract(context.getClickedPos().getCenter());
        var worldAngle = (float) (Mth.atan2(offset.x, -offset.z) * Mth.RAD_TO_DEG);
        var localAngle = worldAngle - state.getValue(JSGProperties.ROTATION_PROPERTY) * 22.5f;
        return Direction.fromYRot(localAngle + Direction.NORTH.toYRot());
    }

    /**
     *
     * @return list of segments for each side of the block
     */
    public abstract List<LightSegment> getLightSegments(Direction facing);

    public record LightSegment(Function<Boolean, AtlantisModels> modelSupplier,
                               BiPredicate<Integer, Boolean> litUpPredicate) {
    }
}
