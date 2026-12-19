package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class OneSegmentLightPillarBlock extends SegmentsLightPillarBlock {
    @Override
    public int getSegmentCount() {
        return 1;
    }

    @Override
    public List<LightSegment> getLightSegments(Direction facing) {
        return List.of(
                new LightSegment(
                        (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_ALL_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_ALL_LIGHTS_OFF,
                        (pattern, isLit) -> isLit && (pattern != 0)
                )
        );
    }
}
