package dev.tauri.jsgatlantis.common.registry;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.common.block.OneSegmentLightPillarBlock;
import dev.tauri.jsgatlantis.common.block.ThreeSegmentsLightPillarBlock;
import dev.tauri.jsgatlantis.common.block.TwoSegmentsLightPillarBlock;
import dev.tauri.jsgcore.common.registry.helper.DeferredRegisterWrapper;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import net.minecraft.world.level.block.Block;

public class AtlantisBlocks {
    private static final DeferredRegisterWrapper<Block> REGISTER = JSGAtlantis.REGISTRY_HELPER.block();

    /*
     * Decorative blocks
     */
    public static final RegistryObjectWrapper<Block> CIRCULAR_PILLAR_FULL = REGISTER.register("one_segment_circular_pillar", OneSegmentLightPillarBlock::new);
    public static final RegistryObjectWrapper<Block> CIRCULAR_PILLAR_2_SEGMENTS = REGISTER.register("two_segments_circular_pillar", TwoSegmentsLightPillarBlock::new);
    public static final RegistryObjectWrapper<Block> CIRCULAR_PILLAR_3_SEGMENTS = REGISTER.register("three_segments_circular_pillar", ThreeSegmentsLightPillarBlock::new);

    public static void init() {
    }
}
