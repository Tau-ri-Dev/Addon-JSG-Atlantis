package dev.tauri.jsgatlantis.datagen;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.common.registry.AtlantisBlocks;
import dev.tauri.jsgcore.datagen.CoreItemModelProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.common.data.ExistingFileHelper;

import java.util.List;

public class AtlantisItemModelProvider extends CoreItemModelProvider {
    public AtlantisItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, JSGAtlantis.MOD_ID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        List.of(
                AtlantisBlocks.CIRCULAR_PILLAR_FULL,
                AtlantisBlocks.CIRCULAR_PILLAR_2_SEGMENTS,
                AtlantisBlocks.CIRCULAR_PILLAR_3_SEGMENTS
        ).forEach(block -> blockOBJModel(block, ItemDisplayContext.values()));
    }
}
