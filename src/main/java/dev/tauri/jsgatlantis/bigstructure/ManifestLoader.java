package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgcore.mapping.JSGMapping;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads and caches {@link BigStructureManifest}s.
 * <p>
 * Same lookup order as vanilla templates: the world's {@code generated/<ns>/structures/<path>/manifest.json} first
 * (written by the Big Structure Block), then {@code data/<ns>/structures/<path>/manifest.json} from mods and datapacks.
 */
public final class ManifestLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    public static final String MANIFEST_FILE = "manifest";

    private static final Map<ResourceLocation, Optional<BigStructureManifest>> CACHE = new ConcurrentHashMap<>();

    private ManifestLoader() {
    }

    public static Optional<BigStructureManifest> get(MinecraftServer server, ResourceLocation template) {
        return CACHE.computeIfAbsent(template, t -> load(server, t));
    }

    public static void invalidate(ResourceLocation template) {
        CACHE.remove(template);
    }

    public static void clear() {
        CACHE.clear();
    }

    public static Path generatedManifestPath(MinecraftServer server, ResourceLocation template) {
        var generated = server.getWorldPath(LevelResource.GENERATED_DIR).normalize();
        return StructureTemplateManager.createPathToStructure(generated, template.withSuffix("/" + MANIFEST_FILE), ".json");
    }

    public static void write(MinecraftServer server, ResourceLocation template, BigStructureManifest manifest) throws IOException {
        var path = generatedManifestPath(server, template);
        Files.createDirectories(path.getParent());
        var json = BigStructureManifest.CODEC.encodeStart(JsonOps.INSTANCE, manifest).getOrThrow(false, LOGGER::error);
        Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json), StandardCharsets.UTF_8);
        invalidate(template);
    }

    private static Optional<BigStructureManifest> load(MinecraftServer server, ResourceLocation template) {
        try {
            var generated = generatedManifestPath(server, template);
            if (Files.isRegularFile(generated)) {
                try (Reader reader = Files.newBufferedReader(generated, StandardCharsets.UTF_8)) {
                    return parse(template, JsonParser.parseReader(reader));
                }
            }
            var resourceId = JSGMapping.rl(template.getNamespace(), "structures/" + template.getPath() + "/" + MANIFEST_FILE + ".json");
            var resource = server.getResourceManager().getResource(resourceId);
            if (resource.isPresent()) {
                try (Reader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                    return parse(template, JsonParser.parseReader(reader));
                }
            }
            LOGGER.error("Big structure manifest {} not found", template);
        } catch (Exception e) {
            LOGGER.error("Failed to load big structure manifest {}", template, e);
        }
        return Optional.empty();
    }

    private static Optional<BigStructureManifest> parse(ResourceLocation template, JsonElement json) {
        return BigStructureManifest.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> LOGGER.error("Invalid big structure manifest {}: {}", template, err));
    }
}
