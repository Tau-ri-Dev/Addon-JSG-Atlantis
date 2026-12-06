package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgcore.mapping.JSGMapping;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;

import java.util.List;
import java.util.Optional;

/**
 * Data-driven definition of a big structure: {@code data/<namespace>/big_structures/<name>.json}.
 * Can also be registered from code via {@link BigStructureRegistry#register(ResourceLocation, BigStructureDefinition)}.
 *
 * @param template          base path of the pieces and manifest ({@code <ns>:<path>} → {@code data/<ns>/structures/<path>/manifest.json})
 * @param ignoreAir         if true, air in the pieces does not replace existing blocks (terrain stays)
 * @param terrainAdaptation how terrain is shaped around the structure during natural generation, like vanilla structures
 *                          ({@code none}, {@code beard_thin}, {@code beard_box}, {@code bury}); {@code beard_box} suits most
 *                          big structures: terrain inside the structure is removed and gaps below are filled, with a
 *                          smooth transition around it
 * @param jigsawMaxDepth    maximum depth of jigsaw expansion from the structure's jigsaw blocks (0 disables jigsaws)
 * @param jigsawMaxDistance how far (in blocks) jigsaw pieces may reach outside of the structure's bounding box
 * @param worldgen          natural generation settings; empty → the structure is placed only by command / code
 */
public record BigStructureDefinition(ResourceLocation template, boolean ignoreAir, TerrainAdjustment terrainAdaptation,
                                     int jigsawMaxDepth, int jigsawMaxDistance,
                                     Optional<Worldgen> worldgen) {

    public static final Codec<BigStructureDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("template").forGetter(BigStructureDefinition::template),
            Codec.BOOL.optionalFieldOf("ignore_air", false).forGetter(BigStructureDefinition::ignoreAir),
            TerrainAdjustment.CODEC.optionalFieldOf("terrain_adaptation", TerrainAdjustment.NONE).forGetter(BigStructureDefinition::terrainAdaptation),
            Codec.intRange(0, 20).optionalFieldOf("jigsaw_max_depth", 7).forGetter(BigStructureDefinition::jigsawMaxDepth),
            Codec.intRange(0, 256).optionalFieldOf("jigsaw_max_distance", 96).forGetter(BigStructureDefinition::jigsawMaxDistance),
            Worldgen.CODEC.optionalFieldOf("worldgen").forGetter(BigStructureDefinition::worldgen)
    ).apply(i, BigStructureDefinition::new));

    /**
     * Simple definition without worldgen, for structures placed only from code.
     */
    public static BigStructureDefinition commandOnly(ResourceLocation template) {
        return new BigStructureDefinition(template, false, TerrainAdjustment.NONE, 7, 96, Optional.empty());
    }

    public enum YPlacement implements StringRepresentable {
        /**
         * Average terrain height (from the noise generator) at the center and four corners, plus {@code y_offset}.
         */
        SURFACE("surface"),
        /**
         * Exactly {@code y_offset} (absolute Y of the structure's bottom).
         */
        FIXED("fixed");

        public static final Codec<YPlacement> CODEC = StringRepresentable.fromEnum(YPlacement::values);
        private final String name;

        YPlacement(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * @param dimensions     dimensions the structure can generate in
     * @param biomes         biome ids or {@code #tags} required at the structure center; empty = any biome
     * @param spacing        size of one placement region in chunks (like vanilla random_spread)
     * @param separation     minimum distance in chunks between candidates of neighbouring regions
     * @param salt           random salt, make it unique per structure
     * @param yPlacement     how the bottom Y is computed
     * @param yOffset        offset added to the surface height, or the absolute Y for {@link YPlacement#FIXED}
     * @param randomRotation rotate each generated instance randomly
     */
    public record Worldgen(List<ResourceLocation> dimensions, List<String> biomes, int spacing, int separation,
                           int salt, YPlacement yPlacement, int yOffset, boolean randomRotation) {
        public static final Codec<Worldgen> CODEC = RecordCodecBuilder.<Worldgen>create(i -> i.group(
                ResourceLocation.CODEC.listOf().optionalFieldOf("dimensions", List.of(JSGMapping.rl("minecraft:overworld"))).forGetter(Worldgen::dimensions),
                Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(Worldgen::biomes),
                Codec.intRange(1, 4096).fieldOf("spacing").forGetter(Worldgen::spacing),
                Codec.intRange(0, 4096).fieldOf("separation").forGetter(Worldgen::separation),
                Codec.INT.fieldOf("salt").forGetter(Worldgen::salt),
                YPlacement.CODEC.optionalFieldOf("y_placement", YPlacement.SURFACE).forGetter(Worldgen::yPlacement),
                Codec.INT.optionalFieldOf("y_offset", 0).forGetter(Worldgen::yOffset),
                Codec.BOOL.optionalFieldOf("random_rotation", true).forGetter(Worldgen::randomRotation)
        ).apply(i, Worldgen::new)).flatXmap(Worldgen::validate, Worldgen::validate);

        private static DataResult<Worldgen> validate(Worldgen w) {
            return w.separation() < w.spacing()
                    ? DataResult.success(w)
                    : DataResult.error(() -> "separation must be smaller than spacing");
        }

        public boolean biomeMatches(Holder<Biome> biome) {
            if (biomes.isEmpty()) return true;
            for (var entry : biomes) {
                if (entry.startsWith("#")) {
                    if (biome.is(TagKey.create(Registries.BIOME, JSGMapping.rl(entry.substring(1)))))
                        return true;
                } else if (biome.is(JSGMapping.rl(entry))) {
                    return true;
                }
            }
            return false;
        }
    }
}
