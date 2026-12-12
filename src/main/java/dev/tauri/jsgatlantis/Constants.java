package dev.tauri.jsgatlantis;

import dev.tauri.jsg.api.JSGApi;
import dev.tauri.jsgcore.common.registry.helper.builder.block.BlockRegistryHelperGeneric;

public class Constants {
    public static final BlockRegistryHelperGeneric ATLANTIS_BLOCK_HELPER = new BlockRegistryHelperGeneric(JSGAtlantis.REGISTRY_HELPER::block);
}
