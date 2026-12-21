package dev.tauri.jsgatlantis.datagen;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.common.registry.AtlantisBlocks;
import dev.tauri.jsgcore.JSGCore;
import dev.tauri.jsgcore.datagen.CoreBlockStateProvider;
import dev.tauri.jsgcore.mapping.JSGMapping;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;

import java.util.List;

public class AtlantisBlockStateProvider extends CoreBlockStateProvider {
    public AtlantisBlockStateProvider(PackOutput output, ExistingFileHelper exFileHelper) {
        super(output, JSGAtlantis.MOD_ID, exFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        List.of(
                AtlantisBlocks.CIRCULAR_PILLAR_FULL,
                AtlantisBlocks.CIRCULAR_PILLAR_2_SEGMENTS,
                AtlantisBlocks.CIRCULAR_PILLAR_3_SEGMENTS
        ).forEach(block -> {
            var model = models().getBuilder(getRL(block.get()).getPath()).texture("particle", JSGMapping.rl(JSGCore.MOD_ID, "block/materials/naquadah_alloy_block"));
            getVariantBuilder(block.get()).partialState().modelForState().modelFile(model).addModel();
        });
    }
}
