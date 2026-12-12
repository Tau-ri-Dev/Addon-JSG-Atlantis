package dev.tauri.jsgatlantis.common.registry;

import dev.tauri.jsgatlantis.JSGAtlantis;
import net.minecraftforge.eventbus.api.IEventBus;

public class AtlantisRegistriesInit {
    public static void init() {
        AtlantisBlocks.init();
        AtlantisTabs.init();
        AtlantisBlockEntities.init();
    }

    public static void register(IEventBus bus) {
        JSGAtlantis.REGISTRY_HELPER.register(bus);
    }
}
