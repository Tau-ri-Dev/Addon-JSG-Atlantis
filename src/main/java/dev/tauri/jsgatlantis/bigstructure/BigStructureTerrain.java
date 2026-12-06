package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgatlantis.bigstructure.jigsaw.BigStructureJigsawExpander;
import dev.tauri.jsgatlantis.mixin.BeardifierAccessor;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Terrain adaptation for big structures, working like vanilla structure terrain adaptation ({@code beard_thin},
 * {@code beard_box}, {@code bury}): the noise generator shapes the terrain around the structure before any block of it
 * is placed. Called from the {@code Beardifier} mixin for every generated chunk.
 * <p>
 * Every existing bottom-layer piece column of the structure becomes one box spanning the structure's full height, so
 * empty parts of the structure grid don't flatten terrain. Rigid jigsaw pieces are added like vanilla does.
 * Only applies to natural generation; structures placed by command go into existing terrain.
 */
public final class BigStructureTerrain {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    /**
     * Same as vanilla: terrain is affected up to 12 blocks from a box.
     */
    private static final int KERNEL_RADIUS = Beardifier.BEARD_KERNEL_RADIUS;
    private static final int GROUND_LEVEL_DELTA = 1;

    private BigStructureTerrain() {
    }

    /**
     * @return a beardifier containing the vanilla pieces plus big structure boxes, or null if no big structure is near
     */
    @Nullable
    public static Beardifier extend(LevelAccessor levelAccessor, ChunkPos chunkPos, Beardifier vanilla) {
        if (BigStructureRegistry.all().isEmpty()) return null;
        ServerLevel level;
        if (levelAccessor instanceof ServerLevel s) level = s;
        else if (levelAccessor instanceof WorldGenLevel w) level = w.getLevel();
        else return null;

        try {
            var area = new BoundingBox(chunkPos.getMinBlockX() - KERNEL_RADIUS, level.getMinBuildHeight(), chunkPos.getMinBlockZ() - KERNEL_RADIUS,
                    chunkPos.getMaxBlockX() + KERNEL_RADIUS, level.getMaxBuildHeight() - 1, chunkPos.getMaxBlockZ() + KERNEL_RADIUS);
            ObjectArrayList<Beardifier.Rigid> rigids = null;
            for (var instance : BigStructureLocator.findIntersecting(level, area)) {
                var adaptation = instance.definition().terrainAdaptation();
                if (adaptation == TerrainAdjustment.NONE) continue;
                if (rigids == null) rigids = new ObjectArrayList<>();

                var box = instance.boundingBox();
                var manifest = instance.manifest();
                for (var index : manifest.pieces()) {
                    if (index.getY() != 0) continue;
                    var pieceBox = instance.pieceBox(index);
                    var column = new BoundingBox(pieceBox.minX(), box.minY(), pieceBox.minZ(), pieceBox.maxX(), box.maxY(), pieceBox.maxZ());
                    if (column.intersects(area))
                        rigids.add(new Beardifier.Rigid(column, adaptation, GROUND_LEVEL_DELTA));
                }
                if (instance.hasJigsaws() && instance.jigsawBox().intersects(area)) {
                    for (var piece : BigStructureJigsawExpander.getPieces(level, instance)) {
                        if (piece.getElement().getProjection() == StructureTemplatePool.Projection.RIGID && piece.getBoundingBox().intersects(area))
                            rigids.add(new Beardifier.Rigid(piece.getBoundingBox(), adaptation, piece.getGroundLevelDelta()));
                    }
                }
            }
            if (rigids == null || rigids.isEmpty()) return null;

            var vanillaAccess = (BeardifierAccessor) (Object) vanilla;
            var pieces = vanillaAccess.jsg$pieces();
            while (pieces.hasNext()) rigids.add(pieces.next());
            pieces.back(Integer.MAX_VALUE);
            var junctions = new ObjectArrayList<JigsawJunction>();
            var vanillaJunctions = vanillaAccess.jsg$junctions();
            while (vanillaJunctions.hasNext()) junctions.add(vanillaJunctions.next());
            vanillaJunctions.back(Integer.MAX_VALUE);
            return new Beardifier(rigids.iterator(), junctions.iterator());
        } catch (Exception e) {
            LOGGER.error("Big structure terrain adaptation failed in chunk {}", chunkPos, e);
            return null;
        }
    }
}
