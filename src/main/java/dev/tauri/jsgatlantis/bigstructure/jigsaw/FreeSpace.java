package dev.tauri.jsgatlantis.bigstructure.jigsaw;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Space jigsaw pieces may still be placed into. Works like the {@code VoxelShape} vanilla uses in
 * {@code JigsawPlacement}, plus an optional check against the big structure's own built blocks.
 */
public final class FreeSpace {
    private final BoundingBox limit;
    private final List<BoundingBox> taken = new ArrayList<>();
    @Nullable
    private final Predicate<BoundingBox> blocked;

    /**
     * @param limit   pieces must lie completely inside this box
     * @param blocked returns true if the box collides with something that is not a jigsaw piece (may be null)
     */
    public FreeSpace(BoundingBox limit, @Nullable Predicate<BoundingBox> blocked) {
        this.limit = limit;
        this.blocked = blocked;
    }

    public boolean fits(BoundingBox box) {
        if (box.minX() < limit.minX() || box.minY() < limit.minY() || box.minZ() < limit.minZ()
                || box.maxX() > limit.maxX() || box.maxY() > limit.maxY() || box.maxZ() > limit.maxZ())
            return false;
        for (var t : taken)
            if (t.intersects(box)) return false;
        return blocked == null || !blocked.test(box);
    }

    public void occupy(BoundingBox box) {
        taken.add(box);
    }
}
