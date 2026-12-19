package dev.tauri.jsgatlantis.client;

import dev.tauri.jsgcore.client.IModelsHolder;
import dev.tauri.jsgcore.client.LoadersHolder;
import dev.tauri.jsgcore.common.entity.BiomeOverlayInstance;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public enum AtlantisModels implements IModelsHolder {
    CIRCULAR_LIGHT_PILLAR_BASE("block/circular_light_pillar/base.obj", "block/circular_light_pillar/base", false),


    CIRCULAR_LIGHT_PILLAR_ALL_LIGHTS_ON("block/circular_light_pillar/all_lights.obj", "block/circular_light_pillar/lights_on", false),
    CIRCULAR_LIGHT_PILLAR_ALL_LIGHTS_OFF("block/circular_light_pillar/all_lights.obj", "block/circular_light_pillar/lights_off", false),


    CIRCULAR_LIGHT_PILLAR_2_TOP_LIGHTS_ON("block/circular_light_pillar/double_top_lights.obj", "block/circular_light_pillar/lights_on", false),
    CIRCULAR_LIGHT_PILLAR_2_BOTTOM_LIGHTS_ON("block/circular_light_pillar/double_bottom_lights.obj", "block/circular_light_pillar/lights_on", false),

    CIRCULAR_LIGHT_PILLAR_2_TOP_LIGHTS_OFF("block/circular_light_pillar/double_top_lights.obj", "block/circular_light_pillar/lights_off", false),
    CIRCULAR_LIGHT_PILLAR_2_BOTTOM_LIGHTS_OFF("block/circular_light_pillar/double_bottom_lights.obj", "block/circular_light_pillar/lights_off", false),


    CIRCULAR_LIGHT_PILLAR_3_TOP_LIGHTS_ON("block/circular_light_pillar/triple_top_lights.obj", "block/circular_light_pillar/lights_on", false),
    CIRCULAR_LIGHT_PILLAR_3_MIDDLE_LIGHTS_ON("block/circular_light_pillar/triple_middle_lights.obj", "block/circular_light_pillar/lights_on", false),
    CIRCULAR_LIGHT_PILLAR_3_BOTTOM_LIGHTS_ON("block/circular_light_pillar/triple_bottom_lights.obj", "block/circular_light_pillar/lights_on", false),

    CIRCULAR_LIGHT_PILLAR_3_TOP_LIGHTS_OFF("block/circular_light_pillar/triple_top_lights.obj", "block/circular_light_pillar/lights_off", false),
    CIRCULAR_LIGHT_PILLAR_3_MIDDLE_LIGHTS_OFF("block/circular_light_pillar/triple_middle_lights.obj", "block/circular_light_pillar/lights_off", false),
    CIRCULAR_LIGHT_PILLAR_3_BOTTOM_LIGHTS_OFF("block/circular_light_pillar/triple_bottom_lights.obj", "block/circular_light_pillar/lights_off", false);

    public final ResourceLocation model;
    public final Map<BiomeOverlayInstance, ResourceLocation> biomeTextureResourceMap = new HashMap<>();
    private final List<BiomeOverlayInstance> nonExistingReported = new ArrayList<>();

    AtlantisModels(String modelPath, String texturePath, boolean byOverlay) {
        this.model = ClientConstants.LOADERS_HOLDER.model().getModelResource(modelPath);
        loadEntry(texturePath, byOverlay);
    }

    @Override
    public @NotNull LoadersHolder getLoadersHolder() {
        return ClientConstants.LOADERS_HOLDER;
    }

    @Override
    public @NotNull ResourceLocation getModelLocation() {
        return model;
    }

    @Override
    public @NotNull Map<BiomeOverlayInstance, ResourceLocation> getBiomeTextureResourceMap() {
        return biomeTextureResourceMap;
    }

    @Override
    public @NotNull List<BiomeOverlayInstance> getNonExistingTexturesReported() {
        return nonExistingReported;
    }
}
