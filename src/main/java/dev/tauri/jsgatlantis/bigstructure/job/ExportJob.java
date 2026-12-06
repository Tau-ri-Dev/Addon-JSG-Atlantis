package dev.tauri.jsgatlantis.bigstructure.job;

import dev.tauri.jsgatlantis.bigstructure.BigStructureManifest;
import dev.tauri.jsgatlantis.bigstructure.BigStructures;
import dev.tauri.jsgatlantis.bigstructure.ManifestLoader;
import dev.tauri.jsgatlantis.bigstructure.OccupancyCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import dev.tauri.jsgatlantis.bigstructure.PieceColumnCache;
import net.minecraft.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Saves a region of the world as a big structure: a grid of piece templates plus a manifest, written to the world's
 * {@code generated/<ns>/structures/<path>/} folder (the same place the vanilla structure block saves to).
 * <p>
 * The server thread only takes a cheap {@link PieceSnapshot} of each piece (copies of the chunk sections plus block
 * entity / entity NBT); building the template, compressing and writing it runs on background threads, a few pieces at
 * a time.
 * <p>
 * Structure void blocks are not saved (as in vanilla), so they keep whatever is in the world when placed.
 * Pieces containing nothing but air/void (and no entities) are skipped.
 */
public class ExportJob implements BigStructureJobs.Job {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    private static final int MAX_IN_FLIGHT = 3;
    private final ServerLevel level;
    private final ResourceLocation template;
    private final BlockPos from;
    private final Vec3i size;
    private final Vec3i pieceSize;
    private final boolean includeEntities;
    @Nullable
    private final Consumer<Component> feedback;

    private final List<Vec3i> allPieces = new ArrayList<>();
    private final List<Vec3i> savedPieces = new ArrayList<>();
    private final List<BigStructureManifest.JigsawInfo> jigsaws = new ArrayList<>();
    private final List<ChunkPos> ticketed = new ArrayList<>();
    private final ArrayDeque<Pending> inFlight = new ArrayDeque<>();
    private final BigStructureManifest layout;
    private final long startNanos = System.nanoTime();
    private int next = -1;
    private int done = 0;
    private long snapshotNanos, maxSnapshotNanos;
    private final java.util.concurrent.atomic.AtomicLong backgroundNanos = new java.util.concurrent.atomic.AtomicLong();
    private int lastReportedPercent = 0;

    /**
     * @param from min corner of the region
     */
    public ExportJob(ServerLevel level, ResourceLocation template, BlockPos from, Vec3i size, Vec3i pieceSize,
                     boolean includeEntities, @Nullable Consumer<Component> feedback) {
        this.level = level;
        this.template = template;
        this.from = from;
        this.size = size;
        this.pieceSize = pieceSize;
        this.includeEntities = includeEntities;
        this.feedback = feedback;
        this.layout = new BigStructureManifest(size, pieceSize, List.of(), List.of());
        var grid = layout.gridCount();
        for (int y = 0; y < grid.getY(); y++)
            for (int x = 0; x < grid.getX(); x++)
                for (int z = 0; z < grid.getZ(); z++)
                    allPieces.add(new Vec3i(x, y, z));
    }

    public int pieceCount() {
        return allPieces.size();
    }

    @Override
    public BigStructureJobs.Result step(MinecraftServer server) throws Exception {
        if (next < 0) {
            deleteOldPieces(server);
            next = 0;
            return BigStructureJobs.Result.CONTINUE;
        }
        boolean progressed = collectFinished();

        if (next < allPieces.size() && inFlight.size() < MAX_IN_FLIGHT) {
            var pieceIndex = allPieces.get(next);
            var offset = layout.pieceOffset(pieceIndex);
            var realSize = layout.pieceRealSize(pieceIndex);
            var min = from.offset(offset);

            // load the piece's chunks in the background first
            var pieceChunks = new ArrayList<ChunkPos>();
            for (int cx = min.getX() >> 4; cx <= (min.getX() + realSize.getX() - 1) >> 4; cx++)
                for (int cz = min.getZ() >> 4; cz <= (min.getZ() + realSize.getZ() - 1) >> 4; cz++)
                    pieceChunks.add(new ChunkPos(cx, cz));
            if (!ticketed.equals(pieceChunks)) {
                releaseTickets();
                pieceChunks.forEach(c -> level.getChunkSource().addRegionTicket(PlacementJob.TICKET, c, 0, c));
                ticketed.addAll(pieceChunks);
            }
            for (var c : pieceChunks)
                if (level.getChunkSource().getChunkNow(c.x, c.z) == null)
                    return progressed ? BigStructureJobs.Result.CONTINUE : BigStructureJobs.Result.WAIT;

            // cheap copy on the server thread, the heavy part (iterating blocks, NBT, compression, IO) runs async
            long t = System.nanoTime();
            var snapshot = PieceSnapshot.take(level, min, realSize, includeEntities);
            t = System.nanoTime() - t;
            snapshotNanos += t;
            maxSnapshotNanos = Math.max(maxSnapshotNanos, t);
            releaseTickets();
            var pieceId = BigStructureManifest.pieceTemplateId(template, pieceIndex);
            var path = level.getStructureManager().getPathToGeneratedStructure(pieceId, ".nbt");
            var future = CompletableFuture.supplyAsync(() -> {
                long b = System.nanoTime();
                var built = snapshot.build();
                if (built.tag() != null) {
                    try {
                        Files.createDirectories(path.getParent());
                        try (var out = Files.newOutputStream(path)) {
                            NbtIo.writeCompressed(built.tag(), out);
                        }
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
                backgroundNanos.addAndGet(System.nanoTime() - b);
                return built;
            }, Util.backgroundExecutor());
            inFlight.add(new Pending(pieceIndex, offset, pieceId, future));
            next++;
            return BigStructureJobs.Result.CONTINUE;
        }

        if (next >= allPieces.size() && inFlight.isEmpty()) {
            ManifestLoader.write(server, template, new BigStructureManifest(size, pieceSize, savedPieces, jigsaws));
            BigStructures.clearCaches();
            LOGGER.info("Saved big structure {}: {}/{} pieces, {} jigsaws in {} s; server thread snapshots avg {} ms, max {} ms per piece; background build+write avg {} ms per piece",
                    template, savedPieces.size(), allPieces.size(), jigsaws.size(),
                    String.format("%.1f", (System.nanoTime() - startNanos) / 1e9),
                    String.format("%.2f", snapshotNanos / 1e6 / allPieces.size()), String.format("%.2f", maxSnapshotNanos / 1e6),
                    String.format("%.1f", backgroundNanos.get() / 1e6 / allPieces.size()));
            if (feedback != null)
                feedback.accept(Component.literal("Saved big structure " + template + ": " + savedPieces.size() + "/" + allPieces.size()
                        + " pieces, " + jigsaws.size() + " jigsaws → " + ManifestLoader.generatedManifestPath(server, template).getParent()));
            return BigStructureJobs.Result.DONE;
        }
        return progressed ? BigStructureJobs.Result.CONTINUE : BigStructureJobs.Result.WAIT;
    }

    /**
     * Takes the results of finished background builds, in piece order.
     */
    private boolean collectFinished() throws Exception {
        boolean any = false;
        while (!inFlight.isEmpty() && inFlight.peek().future().isDone()) {
            var pending = inFlight.poll();
            PieceSnapshot.Built built;
            try {
                built = pending.future().join();
            } catch (CompletionException e) {
                throw e.getCause() instanceof Exception cause ? cause : e;
            }
            level.getStructureManager().remove(pending.pieceId());
            OccupancyCache.invalidate(pending.pieceId());
            PieceColumnCache.invalidate(pending.pieceId());
            if (built.tag() != null) {
                savedPieces.add(pending.index());
                for (var jigsaw : built.jigsaws()) jigsaws.add(jigsaw.offset(pending.offset()));
            }
            done++;
            report();
            any = true;
        }
        return any;
    }

    private record Pending(Vec3i index, Vec3i offset, ResourceLocation pieceId, CompletableFuture<PieceSnapshot.Built> future) {
    }

    private void releaseTickets() {
        ticketed.forEach(c -> level.getChunkSource().removeRegionTicket(PlacementJob.TICKET, c, 0, c));
        ticketed.clear();
    }

    @Override
    public void cleanup() {
        releaseTickets();
        inFlight.forEach(p -> p.future().cancel(false));
        inFlight.clear();
    }

    private void report() {
        int percent = done * 100 / allPieces.size();
        if (feedback != null && done > 1 && percent >= lastReportedPercent + 25 && done < allPieces.size()) {
            lastReportedPercent = percent;
            feedback.accept(Component.literal("Saving " + template + ": " + percent + "%"));
        }
    }

    /**
     * Removes piece files of a previous save of the same name, so a smaller new save doesn't leave stale pieces.
     */
    private void deleteOldPieces(MinecraftServer server) throws IOException {
        var dir = ManifestLoader.generatedManifestPath(server, template).getParent();
        if (!Files.isDirectory(dir)) return;
        try (var files = Files.list(dir)) {
            for (var file : files.toList()) {
                var name = file.getFileName().toString();
                if (name.startsWith("piece_") && name.endsWith(".nbt")) Files.delete(file);
            }
        }
    }

    @Override
    public void onError(Exception e) {
        if (feedback != null) feedback.accept(Component.literal("Saving " + template + " failed: " + e.getMessage()));
    }
}
