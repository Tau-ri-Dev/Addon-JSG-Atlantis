package dev.tauri.jsgatlantis.bigstructure;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * All known big structure definitions.
 * <p>
 * Definitions come from two sources:
 * <ul>
 *     <li>datapacks: {@code data/<namespace>/big_structures/<name>.json} (reloaded with {@code /reload})</li>
 *     <li>code: {@link #register(ResourceLocation, BigStructureDefinition)} (kept across reloads, datapacks can override them)</li>
 * </ul>
 */
public final class BigStructureRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");

    private static final Map<ResourceLocation, BigStructureDefinition> CODE_DEFINITIONS = new ConcurrentHashMap<>();
    private static volatile Map<ResourceLocation, BigStructureDefinition> dataDefinitions = Map.of();
    private static volatile Map<ResourceLocation, BigStructureDefinition> merged = Map.of();

    private BigStructureRegistry() {
    }

    /**
     * Registers a definition from code. Call during mod construction or common setup.
     */
    public static void register(ResourceLocation id, BigStructureDefinition definition) {
        CODE_DEFINITIONS.put(id, definition);
        rebuild();
    }

    @Nullable
    public static BigStructureDefinition get(ResourceLocation id) {
        return merged.get(id);
    }

    public static Map<ResourceLocation, BigStructureDefinition> all() {
        return merged;
    }

    private static void rebuild() {
        var map = new LinkedHashMap<>(CODE_DEFINITIONS);
        map.putAll(dataDefinitions);
        merged = Collections.unmodifiableMap(map);
    }

    public static class ReloadListener extends SimpleJsonResourceReloadListener {
        private static final Gson GSON = new GsonBuilder().create();

        public ReloadListener() {
            super(GSON, "big_structures");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> entries, ResourceManager resourceManager, ProfilerFiller profiler) {
            var map = new LinkedHashMap<ResourceLocation, BigStructureDefinition>();
            entries.forEach((id, json) -> BigStructureDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> LOGGER.error("Failed to load big structure {}: {}", id, err))
                    .ifPresent(def -> map.put(id, def)));
            dataDefinitions = map;
            rebuild();
            BigStructures.clearCaches();
            LOGGER.info("Loaded {} big structure definitions", merged.size());
        }
    }
}
