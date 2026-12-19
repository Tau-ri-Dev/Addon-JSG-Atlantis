package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.block.util.WrenchRotatable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class SegmentsLightPillarBlock extends LightPillarBlock implements WrenchRotatable {
    public abstract int getSegmentCount();

    @Override
    public void onWrenchUse(BlockState blockState, UseOnContext useOnContext) {
        var level = useOnContext.getLevel();
        var pos = useOnContext.getClickedPos();
        var face = useOnContext.getClickedFace();
        if (face.getAxis() == Direction.Axis.Y) return;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LightPillarBE pillar)
            pillar.cycleSidePattern(face, getSegmentCount());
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
