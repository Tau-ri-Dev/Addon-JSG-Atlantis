package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.util.CachedSupplier;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class ThreeSegmentsLightPillarBlock extends SegmentsLightPillarBlock {
    protected static final CachedSupplier<List<LightSegment>> LIGHT_SEGMENTS = new CachedSupplier<>(() -> List.of(
            new LightSegment(
                    (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_TOP_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_TOP_LIGHTS_OFF,
                    (pattern, isLit) -> isLit && (pattern & 0b100) != 0
            ),
            new LightSegment(
                    (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_MIDDLE_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_MIDDLE_LIGHTS_OFF,
                    (pattern, isLit) -> isLit && (pattern & 0b010) != 0
            ),
            new LightSegment(
                    (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_BOTTOM_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_3_BOTTOM_LIGHTS_OFF,
                    (pattern, isLit) -> isLit && (pattern & 0b001) != 0
            )
    ));

    @Override
    public int getSegmentCount() {
        return 3;
    }

    @Override
    public List<LightSegment> getLightSegments(Direction facing) {
        return LIGHT_SEGMENTS.get();
    }
}
