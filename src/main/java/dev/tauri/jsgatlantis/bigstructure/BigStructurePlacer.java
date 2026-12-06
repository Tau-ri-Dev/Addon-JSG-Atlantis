package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgatlantis.bigstructure.jigsaw.BigStructureJigsawExpander;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Places the part of a {@link StructureInstance} that lies inside a given box (normally one chunk).
 * <p>
 * Placement only depends on the instance and the box, never on what was placed before, so chunks can be generated
 * in any order and the result is always continuous.
 */
public final class BigStructurePlacer {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    /**
     * Block update flags: send to clients, don't trigger neighbour reactions.
     */
    public static final int FLAGS = 2 | 16;

    private BigStructurePlacer() {
    }

    public enum Mode {
        /**
         * Chunk generation: known shape (no neighbour updates), jigsaws expanded.
         */
        WORLDGEN(true, false),
        /**
         * Placing into a live world (command / code): jigsaws expanded. Like worldgen, block shapes are taken from
         * the templates as saved (no neighbour shape updates), which is several times faster.
         */
        PLACE(true, false),
        /**
         * Loading for editing (Big Structure Block "Load"): jigsaw blocks are kept as they are and nothing is
         * expanded, so the structure can be saved again unchanged.
         */
        EDIT(false, true);

        public final boolean knownShape;
        public final boolean keepJigsaws;

        Mode(boolean knownShape, boolean keepJigsaws) {
            this.knownShape = knownShape;
            this.keepJigsaws = keepJigsaws;
        }
    }

    /**
     * @param level     level to place into (a WorldGenRegion during worldgen, the ServerLevel otherwise)
     * @param server    the server level the structure belongs to
     * @param area      only blocks inside this box are placed
     * @param mode      placement mode
     */
    public static void place(WorldGenLevel level, ServerLevel server, StructureInstance instance, BoundingBox area, Mode mode) {
        var box = instance.boundingBox();
        var templates = server.getStructureManager();
        var random = RandomSource.create(Mth.getSeed(area.minX(), instance.origin().hashCode(), area.minZ()) ^ server.getSeed());

        if (box.intersects(area)) {
            var manifest = instance.manifest();
            for (var index : manifest.pieces()) {
                var pieceBox = instance.pieceBox(index);
                if (!pieceBox.intersects(area)) continue;
                var pieceId = BigStructureManifest.pieceTemplateId(instance.definition().template(), index);
                var columns = PieceColumnCache.get(templates, pieceId);
                if (columns == null) {
                    LOGGER.warn("Missing big structure piece {}", pieceId);
                    continue;
                }
                var settings = new StructurePlaceSettings()
                        .setRotation(instance.rotation())
                        .setBoundingBox(area)
                        .setKnownShape(mode.knownShape)
                        .setIgnoreEntities(false)
                        .setFinalizeEntities(true);
                if (!mode.keepJigsaws)
                    settings.addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).addProcessor(JigsawReplacementProcessor.INSTANCE);
                if (instance.definition().ignoreAir())
                    settings.addProcessor(BlockIgnoreProcessor.AIR);
                var pieceOffset = manifest.pieceOffset(index);
                var pieceSize = manifest.pieceRealSize(index);
                // only the columns of the piece that overlap the area
                for (int cx = 0; cx < columns.countX(); cx++) {
                    for (int cz = 0; cz < columns.countZ(); cz++) {
                        var column = columns.get(cx, cz);
                        if (column == null) continue;
                        var localMin = pieceOffset.offset(PieceColumnCache.Columns.columnOffset(cx, cz));
                        if (!instance.localBoxToWorld(localMin, PieceColumnCache.columnSize(pieceSize, cx, cz)).intersects(area))
                            continue;
                        var pos = instance.toWorld(localMin);
                        column.placeInWorld(level, pos, pos, settings, random, FLAGS);
                    }
                }
            }
        }

        if (!mode.keepJigsaws && instance.definition().jigsawMaxDepth() > 0 && !instance.manifest().jigsaws().isEmpty()
                && instance.jigsawBox().intersects(area)) {
            var generator = server.getChunkSource().getGenerator();
            for (var piece : BigStructureJigsawExpander.getPieces(server, instance)) {
                if (!piece.getBoundingBox().intersects(area)) continue;
                piece.place(level, server.structureManager(), generator, random, area, piece.getPosition(), false);
            }
        }
    }
}
