package dev.tauri.jsgatlantis.bigstructure.job;

import dev.tauri.jsgatlantis.bigstructure.BigStructurePlacer;
import dev.tauri.jsgatlantis.bigstructure.StructureInstance;
import dev.tauri.jsgatlantis.bigstructure.BigStructureManifest;
import dev.tauri.jsgatlantis.bigstructure.PieceColumnCache;
import dev.tauri.jsgatlantis.bigstructure.jigsaw.BigStructureJigsawExpander;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Places a whole {@link StructureInstance} into a live world, one chunk per step.
 * <p>
 * Chunks are requested with tickets a few steps ahead and loaded/generated in the background; a chunk is placed only
 * once it is fully loaded, so the server thread never waits for chunk generation.
 */
public class PlacementJob implements BigStructureJobs.Job {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    public static final TicketType<ChunkPos> TICKET = TicketType.create("jsg_big_structure", Comparator.comparingLong(ChunkPos::toLong));
    /**
     * How many chunks are requested ahead of the one being placed.
     */
    private static final int LOOKAHEAD = 24;

    private final ServerLevel level;
    private final StructureInstance instance;
    private final BigStructurePlacer.Mode mode;
    private final List<ChunkPos> chunks = new ArrayList<>();
    @Nullable
    private final Consumer<Component> feedback;
    @Nullable
    private CompletableFuture<Void> prepare;
    private int index = 0;
    private int requested = 0;
    private int lastReportedPercent = 0;
    private final long startNanos = System.nanoTime();
    private long placeNanos = 0;
    private long maxPlaceNanos = 0;

    public PlacementJob(ServerLevel level, StructureInstance instance, BigStructurePlacer.Mode mode, @Nullable Consumer<Component> feedback) {
        this.level = level;
        this.instance = instance;
        this.mode = mode;
        this.feedback = feedback;
        var box = mode.keepJigsaws ? instance.boundingBox() : instance.jigsawBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
                chunks.add(new ChunkPos(cx, cz));
    }

    public int chunkCount() {
        return chunks.size();
    }

    @Override
    public BigStructureJobs.Result step(MinecraftServer server) {
        if (index >= chunks.size()) return BigStructureJobs.Result.DONE;
        // load all piece templates and expand jigsaws in the background before placing anything
        if (prepare == null) {
            prepare = CompletableFuture.runAsync(() -> {
                var templates = level.getStructureManager();
                for (var piece : instance.manifest().pieces())
                    PieceColumnCache.get(templates, BigStructureManifest.pieceTemplateId(instance.definition().template(), piece));
                if (!mode.keepJigsaws) BigStructureJigsawExpander.getPieces(level, instance);
            }, Util.backgroundExecutor());
        }
        if (!prepare.isDone()) return BigStructureJobs.Result.WAIT;
        if (prepare.isCompletedExceptionally()) prepare.join(); // rethrows -> job fails with the cause
        // radius 1: the chunk and its neighbours are loaded, so block updates at the chunk edges don't load more chunks
        while (requested < chunks.size() && requested < index + LOOKAHEAD) {
            level.getChunkSource().addRegionTicket(TICKET, chunks.get(requested), 1, chunks.get(requested));
            requested++;
        }
        var chunk = chunks.get(index);
        // the neighbours too: placing can read blocks just across the chunk edge (fluids, neighbour checks), and a
        // neighbour that is still generating would then be generated synchronously on the server thread
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (level.getChunkSource().getChunkNow(chunk.x + dx, chunk.z + dz) == null)
                    return BigStructureJobs.Result.WAIT;

        var area = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
        long t = System.nanoTime();
        BigStructurePlacer.place(level, level, instance, area, mode);
        t = System.nanoTime() - t;
        placeNanos += t;
        maxPlaceNanos = Math.max(maxPlaceNanos, t);
        level.getChunkSource().removeRegionTicket(TICKET, chunk, 1, chunk);
        index++;

        int percent = index * 100 / chunks.size();
        if (feedback != null && index > 1 && (percent >= lastReportedPercent + 25 || index == chunks.size())) {
            lastReportedPercent = percent;
            feedback.accept(Component.literal("Placing " + instance.id() + ": " + percent + "%"));
        }
        if (index >= chunks.size()) {
            LOGGER.info("Placed big structure {} at {} ({}, {} chunks) in {} s; placing took avg {} ms, max {} ms per chunk",
                    instance.id(), instance.origin(), instance.rotation(), chunks.size(),
                    String.format("%.1f", (System.nanoTime() - startNanos) / 1e9),
                    String.format("%.2f", placeNanos / 1e6 / chunks.size()), String.format("%.2f", maxPlaceNanos / 1e6));
            return BigStructureJobs.Result.DONE;
        }
        return BigStructureJobs.Result.CONTINUE;
    }

    @Override
    public void cleanup() {
        for (int i = index; i < requested; i++)
            level.getChunkSource().removeRegionTicket(TICKET, chunks.get(i), 1, chunks.get(i));
        requested = index;
    }

    @Override
    public void onError(Exception e) {
        if (feedback != null) feedback.accept(Component.literal("Placing " + instance.id() + " failed: " + e.getMessage()));
    }
}
