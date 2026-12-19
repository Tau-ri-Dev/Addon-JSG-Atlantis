package dev.tauri.jsgatlantis.common.registry;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.client.renderer.blockentity.LightPillarRenderer;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.registry.helper.RegistryHelper;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.List;

public class AtlantisBlockEntities {
    public static final RegistryObjectWrapper<BlockEntityType<LightPillarBE>> LIGHT_PILLAR = JSGAtlantis.REGISTRY_HELPER.be().register("light_pillar", RegistryHelper.beSupplier(LightPillarBE::new, List.of(
            AtlantisBlocks.CIRCULAR_PILLAR_FULL,
            AtlantisBlocks.CIRCULAR_PILLAR_2_SEGMENTS,
            AtlantisBlocks.CIRCULAR_PILLAR_3_SEGMENTS
    )));

    public static void init() {
        JSGAtlantis.REGISTRY_HELPER.beRenderers(() -> List.of(
                new RegistryHelper.BlockEntityRendererPair<>(LIGHT_PILLAR.get(), LightPillarRenderer::new)
        ));
    }
}
