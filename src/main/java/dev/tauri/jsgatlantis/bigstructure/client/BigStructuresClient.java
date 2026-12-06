package dev.tauri.jsgatlantis.bigstructure.client;

import dev.tauri.jsgatlantis.bigstructure.BigStructures;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockEntity;
import dev.tauri.jsgcore.common.registry.helper.RegistryHelper;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * Client-only hooks of the big structure system. Only referenced from lambdas that run on the client.
 */
@OnlyIn(Dist.CLIENT)
public final class BigStructuresClient {
    private BigStructuresClient() {
    }

    public static List<RegistryHelper.BlockEntityRendererPair<?>> renderers() {
        return List.of(new RegistryHelper.BlockEntityRendererPair<>(BigStructures.BLOCK_ENTITY.get(), ctx -> new BigStructureBlockRenderer()));
    }

    public static void openScreen(BigStructureBlockEntity be) {
        Minecraft.getInstance().setScreen(new BigStructureScreen(be));
    }
}
