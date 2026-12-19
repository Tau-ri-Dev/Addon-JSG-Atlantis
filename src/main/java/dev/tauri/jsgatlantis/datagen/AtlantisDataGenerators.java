package dev.tauri.jsgatlantis.datagen;

import dev.tauri.jsgatlantis.JSGAtlantis;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JSGAtlantis.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AtlantisDataGenerators {
    @SubscribeEvent
    public static void generate(GatherDataEvent event) {
        var generator = event.getGenerator();
        var output = generator.getPackOutput();
        var exFileHelper = event.getExistingFileHelper();
        var lookupProvider = event.getLookupProvider();

        generator.addProvider(event.includeClient(), new AtlantisBlockStateProvider(output, exFileHelper));
        generator.addProvider(event.includeClient(), new AtlantisItemModelProvider(output, exFileHelper));

        generator.addProvider(event.includeClient(), new AtlantisLanguageProvider(output, "en_us"));
    }
}
