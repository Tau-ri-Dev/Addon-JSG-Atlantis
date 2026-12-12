package dev.tauri.jsgatlantis.common.registry;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.common.block.LightPillarBlock;
import dev.tauri.jsgcore.common.registry.helper.DeferredRegisterWrapper;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import net.minecraft.world.level.block.Block;

public class AtlantisBlocks {
    private static final DeferredRegisterWrapper<Block> REGISTER = JSGAtlantis.REGISTRY_HELPER.block();

    /*
     * Decorative blocks
     */
    public static final RegistryObjectWrapper<Block> CIRCULAR_PILLAR = REGISTER.register("circular_pillar", LightPillarBlock::new);

    public static void init() {
    }
}
