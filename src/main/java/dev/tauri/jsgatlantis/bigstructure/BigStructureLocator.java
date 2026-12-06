package dev.tauri.jsgatlantis.bigstructure;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Decides where big structures generate naturally.
 * <p>
 * Uses the same grid as vanilla {@code random_spread} structure placement: the world is divided into regions of
 * {@code spacing x spacing} chunks and each region has one candidate chunk. A candidate becomes a structure if the
 * dimension and the biome at its center match. The bottom Y is computed from the noise generator, not from generated
 * blocks, so the result does not depend on which chunks already exist. No state is saved.
 */
public final class BigStructureLocator {
    private static final Cache<Key, Optional<StructureInstance>> CACHE = CacheBuilder.newBuilder()
            .maximumSize(8192)
            .expireAfterAccess(10, TimeUnit.MINUTES)
            .build();

    private record Key(ResourceKey<Level> dimension, long seed, ResourceLocation id, int regionX, int regionZ) {
    }

    private BigStructureLocator() {
    }

    public static void clear() {
        CACHE.invalidateAll();
    }

    /**
     * @return all generated instances whose structure or jigsaw area intersects the box
     */
    public static List<StructureInstance> findIntersecting(ServerLevel level, BoundingBox box) {
        List<StructureInstance> result = new ArrayList<>();
        for (Map.Entry<ResourceLocation, BigStructureDefinition> entry : BigStructureRegistry.all().entrySet()) {
            var def = entry.getValue();
            if (def.worldgen().isEmpty()) continue;
            var wg = def.worldgen().get();
            if (!wg.dimensions().contains(level.dimension().location())) continue;
            var manifest = ManifestLoader.get(level.getServer(), def.template());
            if (manifest.isEmpty()) continue;

            int reach = (Math.max(manifest.get().size().getX(), manifest.get().size().getZ()) + 1) / 2 + (manifest.get().jigsaws().isEmpty() ? 0 : def.jigsawMaxDistance()) + 16;
            int minRegionX = Math.floorDiv((box.minX() - reach) >> 4, wg.spacing());
            int maxRegionX = Math.floorDiv((box.maxX() + reach) >> 4, wg.spacing());
            int minRegionZ = Math.floorDiv((box.minZ() - reach) >> 4, wg.spacing());
            int maxRegionZ = Math.floorDiv((box.maxZ() + reach) >> 4, wg.spacing());
            for (int rx = minRegionX; rx <= maxRegionX; rx++) {
                for (int rz = minRegionZ; rz <= maxRegionZ; rz++) {
                    var instance = instanceInRegion(level, entry.getKey(), def, rx, rz);
                    if (instance.isPresent() && instance.get().jigsawBox().intersects(box))
                        result.add(instance.get());
                }
            }
        }
        return result;
    }

    /**
     * Searches regions in growing squares around {@code from}.
     *
     * @param maxRadiusRegions how many regions to search in each direction
     */
    public static Optional<StructureInstance> locateNearest(ServerLevel level, ResourceLocation id, BlockPos from, int maxRadiusRegions) {
        var def = BigStructureRegistry.get(id);
        if (def == null || def.worldgen().isEmpty()) return Optional.empty();
        var wg = def.worldgen().get();
        if (!wg.dimensions().contains(level.dimension().location())) return Optional.empty();

        var chunk = new ChunkPos(from);
        int cx = Math.floorDiv(chunk.x, wg.spacing());
        int cz = Math.floorDiv(chunk.z, wg.spacing());
        StructureInstance best = null;
        double bestDist = Double.MAX_VALUE;
        for (int r = 0; r <= maxRadiusRegions; r++) {
            for (int rx = cx - r; rx <= cx + r; rx++) {
                for (int rz = cz - r; rz <= cz + r; rz++) {
                    if (Math.abs(rx - cx) != r && Math.abs(rz - cz) != r) continue;
                    var instance = instanceInRegion(level, id, def, rx, rz);
                    if (instance.isEmpty()) continue;
                    double dist = instance.get().center().distSqr(from);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = instance.get();
                    }
                }
            }
            // a found structure can't be beaten by one at least one more ring away
            if (best != null && r > 0) {
                double ringDist = (double) (r * wg.spacing() * 16);
                if (bestDist <= ringDist * ringDist) break;
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<StructureInstance> instanceInRegion(ServerLevel level, ResourceLocation id, BigStructureDefinition def, int regionX, int regionZ) {
        var key = new Key(level.dimension(), level.getSeed(), id, regionX, regionZ);
        try {
            return CACHE.get(key, () -> computeInstance(level, id, def, regionX, regionZ));
        } catch (ExecutionException e) {
            return Optional.empty();
        }
    }

    /**
     * Candidate chunk of a region. Identical to vanilla {@code random_spread} with linear spread, so a vanilla
     * structure set with the same spacing/separation/salt picks the same chunks.
     */
    public static ChunkPos candidateChunk(WorldgenRandom random, long seed, BigStructureDefinition.Worldgen wg, int regionX, int regionZ) {
        random.setLargeFeatureWithSalt(seed, regionX, regionZ, wg.salt());
        int range = wg.spacing() - wg.separation();
        int chunkX = regionX * wg.spacing() + random.nextInt(range);
        int chunkZ = regionZ * wg.spacing() + random.nextInt(range);
        return new ChunkPos(chunkX, chunkZ);
    }

    private static Optional<StructureInstance> computeInstance(ServerLevel level, ResourceLocation id, BigStructureDefinition def, int regionX, int regionZ) {
        var wg = def.worldgen().orElseThrow();
        if (!wg.dimensions().contains(level.dimension().location())) return Optional.empty();
        var manifest = ManifestLoader.get(level.getServer(), def.template());
        if (manifest.isEmpty()) return Optional.empty();

        var random = new WorldgenRandom(new LegacyRandomSource(0L));
        var candidate = candidateChunk(random, level.getSeed(), wg, regionX, regionZ);
        int chunkX = candidate.x;
        int chunkZ = candidate.z;
        var rotation = wg.randomRotation() ? Rotation.getRandom(random) : Rotation.NONE;

        int centerX = (chunkX << 4) + 8;
        int centerZ = (chunkZ << 4) + 8;
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();

        int surfaceY = generator.getBaseHeight(centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        var biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(centerX), QuartPos.fromBlock(surfaceY),
                QuartPos.fromBlock(centerZ), randomState.sampler());
        if (!wg.biomeMatches(biome)) return Optional.empty();

        int bottomY;
        if (wg.yPlacement() == BigStructureDefinition.YPlacement.FIXED) {
            bottomY = wg.yOffset();
        } else {
            int hx = manifest.get().size().getX() / 2 - 1;
            int hz = manifest.get().size().getZ() / 2 - 1;
            int sum = surfaceY;
            int[][] corners = {{-hx, -hz}, {hx, -hz}, {-hx, hz}, {hx, hz}};
            for (var c : corners)
                sum += generator.getBaseHeight(centerX + c[0], centerZ + c[1], Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
            bottomY = sum / 5 + wg.yOffset();
        }
        bottomY = Math.max(level.getMinBuildHeight(), Math.min(bottomY, level.getMaxBuildHeight() - manifest.get().size().getY()));
        return Optional.of(StructureInstance.centered(id, def, manifest.get(), centerX, bottomY, centerZ, rotation));
    }
}
