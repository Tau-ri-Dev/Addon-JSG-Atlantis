package dev.tauri.jsgatlantis.bigstructure;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs once per generated chunk (added to every biome by a Forge biome modifier) and places the parts of all big
 * structures that intersect the chunk.
 */
public class BigStructureFeature extends Feature<NoneFeatureConfiguration> {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    private static final java.util.concurrent.atomic.AtomicLong STATS_CHUNKS = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong STATS_NANOS = new java.util.concurrent.atomic.AtomicLong();

    public BigStructureFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (BigStructureRegistry.all().isEmpty()) return false;
        var level = context.level();
        var serverLevel = level.getLevel();
        var chunk = new ChunkPos(context.origin());
        var chunkBox = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
        boolean placed = false;
        long start = System.nanoTime();
        for (var instance : BigStructureLocator.findIntersecting(serverLevel, chunkBox)) {
            try {
                BigStructurePlacer.place(level, serverLevel, instance, chunkBox, BigStructurePlacer.Mode.WORLDGEN);
                placed = true;
            } catch (Exception e) {
                LOGGER.error("Failed to place big structure {} in chunk {}", instance.id(), chunk, e);
            }
        }
        if (placed) {
            long n = STATS_CHUNKS.incrementAndGet();
            STATS_NANOS.addAndGet(System.nanoTime() - start);
            if (n % 256 == 0)
                LOGGER.debug("Big structure worldgen: {} chunks, avg {} ms per chunk", n, String.format("%.2f", STATS_NANOS.get() / 1e6 / n));
        }
        return placed;
    }
}
