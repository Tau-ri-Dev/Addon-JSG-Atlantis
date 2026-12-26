package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.util.CachedSupplier;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TwoSegmentsLightPillarBlock extends SegmentsLightPillarBlock {
    protected static final CachedSupplier<List<LightSegment>> LIGHT_SEGMENTS = new CachedSupplier<>(() -> List.of(
            new LightSegment(
                    (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_2_TOP_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_2_TOP_LIGHTS_OFF,
                    (pattern, isLit) -> isLit && (pattern & 0b10) != 0
            ),
            new LightSegment(
                    (isLit) -> isLit ? AtlantisModels.CIRCULAR_LIGHT_PILLAR_2_BOTTOM_LIGHTS_ON : AtlantisModels.CIRCULAR_LIGHT_PILLAR_2_BOTTOM_LIGHTS_OFF,
                    (pattern, isLit) -> isLit && (pattern & 0b01) != 0
            )
    ));

    @Override
    public int getSegmentCount() {
        return 2;
    }

    @Override
    public List<LightSegment> getLightSegments(Direction facing) {
        return LIGHT_SEGMENTS.get();
    }
}
