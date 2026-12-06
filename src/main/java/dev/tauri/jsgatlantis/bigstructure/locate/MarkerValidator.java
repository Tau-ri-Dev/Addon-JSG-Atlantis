package dev.tauri.jsgatlantis.bigstructure.locate;

import dev.tauri.jsgatlantis.bigstructure.BigStructureLocator;
import dev.tauri.jsgatlantis.bigstructure.BigStructureRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks at server start that every {@link BigStructureMarker} sits in a structure set whose placement picks the same
 * chunks as its big structure definition. Otherwise {@code /locate} would report wrong or no positions.
 */
public final class MarkerValidator {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");

    private MarkerValidator() {
    }

    public static void validate(MinecraftServer server) {
        var sets = server.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var random = new WorldgenRandom(new LegacyRandomSource(0L));
        long seed = server.getWorldData().worldGenOptions().seed();
        for (var entry : sets.entrySet()) {
            var set = entry.getValue();
            for (var selection : set.structures()) {
                if (!(selection.structure().value() instanceof BigStructureMarker marker)) continue;
                var setId = entry.getKey().location();
                var def = BigStructureRegistry.get(marker.bigStructure());
                if (def == null || def.worldgen().isEmpty()) {
                    LOGGER.error("Structure set {}: big structure {} does not exist or has no worldgen settings", setId, marker.bigStructure());
                    continue;
                }
                var wg = def.worldgen().get();
                boolean ok = set.placement() instanceof RandomSpreadStructurePlacement spread
                        && spread.spreadType() == RandomSpreadType.LINEAR
                        && spread.spacing() == wg.spacing() && spread.separation() == wg.separation();
                if (ok) {
                    var spread = (RandomSpreadStructurePlacement) set.placement();
                    for (int r = -2; r <= 2 && ok; r++) {
                        var expected = BigStructureLocator.candidateChunk(random, seed, wg, r, -r);
                        ok = spread.getPotentialStructureChunk(seed, expected.x, expected.z).equals(expected);
                    }
                }
                if (!ok)
                    LOGGER.error("Structure set {} must use minecraft:random_spread (linear) with spacing {}, separation {} and salt {} "
                            + "to match big structure {} - /locate will report wrong positions", setId, wg.spacing(), wg.separation(), wg.salt(), marker.bigStructure());
            }
        }
    }
}
