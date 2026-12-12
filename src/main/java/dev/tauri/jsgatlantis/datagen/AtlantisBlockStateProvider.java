package dev.tauri.jsgatlantis.datagen;

import dev.tauri.jsgatlantis.JSGAtlantis;
import dev.tauri.jsgcore.datagen.CoreBlockStateProvider;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;

public class AtlantisBlockStateProvider extends CoreBlockStateProvider {
    public AtlantisBlockStateProvider(PackOutput output, ExistingFileHelper exFileHelper) {
        super(output, JSGAtlantis.MOD_ID, exFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {

    }
}
