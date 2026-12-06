package dev.tauri.jsgatlantis.bigstructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One concrete big structure in the world.
 * <p>
 * The structure's local block (0,0,0) is placed at {@link #origin()}; all other local positions are rotated around
 * it by {@link #rotation()}. Use {@link #centered} to create an instance centered on a position.
 *
 * @param id         definition id (used for caching / commands)
 * @param definition the definition
 * @param manifest   the manifest of the definition's template
 * @param origin     world position of local (0,0,0)
 * @param rotation   rotation of the whole structure
 */
public record StructureInstance(ResourceLocation id, BigStructureDefinition definition, BigStructureManifest manifest,
                                BlockPos origin, Rotation rotation) {

    /**
     * Creates an instance whose horizontal center is at {@code centerX, centerZ} and whose bottom layer is at {@code bottomY}.
     */
    public static StructureInstance centered(ResourceLocation id, BigStructureDefinition definition, BigStructureManifest manifest,
                                             int centerX, int bottomY, int centerZ, Rotation rotation) {
        var size = manifest.size();
        var halfLocal = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        var halfRotated = StructureTemplate.transform(halfLocal, Mirror.NONE, rotation, BlockPos.ZERO);
        var origin = new BlockPos(centerX - halfRotated.getX(), bottomY, centerZ - halfRotated.getZ());
        return new StructureInstance(id, definition, manifest, origin, rotation);
    }

    public BlockPos toWorld(BlockPos local) {
        return origin.offset(StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO));
    }

    public BlockPos toLocal(BlockPos world) {
        return StructureTemplate.transform(world.subtract(origin), Mirror.NONE, inverse(rotation), BlockPos.ZERO);
    }

    public BoundingBox boundingBox() {
        return localBoxToWorld(BlockPos.ZERO, manifest.size());
    }

    public BoundingBox pieceBox(Vec3i index) {
        return localBoxToWorld(manifest.pieceOffset(index), manifest.pieceRealSize(index));
    }

    /**
     * @return the box jigsaw pieces of this instance may occupy
     */
    public BoundingBox jigsawBox() {
        if (!hasJigsaws()) return boundingBox();
        return boundingBox().inflatedBy(definition.jigsawMaxDistance());
    }

    public boolean hasJigsaws() {
        return definition.jigsawMaxDepth() > 0 && !manifest.jigsaws().isEmpty();
    }

    public BoundingBox localBoxToWorld(BlockPos localMin, Vec3i size) {
        var a = toWorld(localMin);
        var b = toWorld(localMin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1));
        return BoundingBox.fromCorners(a, b);
    }

    public BlockPos center() {
        return boundingBox().getCenter();
    }

    public static Rotation inverse(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }
}
