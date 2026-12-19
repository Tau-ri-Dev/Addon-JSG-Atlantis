package dev.tauri.jsgatlantis.common.registry;

import dev.tauri.jsgatlantis.JSGAtlantis;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JSGAtlantis.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class AtlantisTabs {
    @SubscribeEvent
    public static void buildTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(AtlantisBlocks.CIRCULAR_PILLAR_FULL);
            event.accept(AtlantisBlocks.CIRCULAR_PILLAR_2_SEGMENTS);
            event.accept(AtlantisBlocks.CIRCULAR_PILLAR_3_SEGMENTS);
        }
    }

    public static void init() {
    }
}
