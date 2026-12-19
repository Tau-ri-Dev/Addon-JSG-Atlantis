package dev.tauri.jsgatlantis.datagen;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgatlantis.common.registry.AtlantisBlocks;
import dev.tauri.jsgcore.datagen.CoreLanguageProvider;
import net.minecraft.data.PackOutput;

public class AtlantisLanguageProvider extends CoreLanguageProvider {
    public AtlantisLanguageProvider(PackOutput output, String locale) {
        super(output, JSGAtlantis.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        addBlock(AtlantisBlocks.CIRCULAR_PILLAR_FULL);
        addBlock(AtlantisBlocks.CIRCULAR_PILLAR_2_SEGMENTS);
        addBlock(AtlantisBlocks.CIRCULAR_PILLAR_3_SEGMENTS);
    }
}
