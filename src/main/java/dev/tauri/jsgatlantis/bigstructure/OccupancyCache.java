package dev.tauri.jsgatlantis.bigstructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.BitSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-piece bitsets of blocks that are "built" (anything except air and structure void).
 * <p>
 * Used for jigsaw collision (grown pieces may fill empty space of the big structure but not its blocks).
 * Computed lazily from the piece templates and cached.
 */
public final class OccupancyCache {
    private static final Set<String> AIR = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");
    private static final Map<ResourceLocation, Optional<Occupancy>> CACHE = new ConcurrentHashMap<>();

    private OccupancyCache() {
    }

    public static void clear() {
        CACHE.clear();
    }

    public static void invalidate(ResourceLocation pieceId) {
        CACHE.remove(pieceId);
    }

    /**
     * @param local position local to the whole structure
     * @return true if the structure has a non-air block there
     */
    public static boolean isOccupied(StructureTemplateManager templates, StructureInstance instance, BlockPos local) {
        var manifest = instance.manifest();
        var size = manifest.size();
        if (local.getX() < 0 || local.getY() < 0 || local.getZ() < 0
                || local.getX() >= size.getX() || local.getY() >= size.getY() || local.getZ() >= size.getZ())
            return false;
        var ps = manifest.pieceSize();
        var index = new Vec3i(local.getX() / ps.getX(), local.getY() / ps.getY(), local.getZ() / ps.getZ());
        var occupancy = get(templates, instance.definition().template(), index);
        if (occupancy == null) return false;
        var off = manifest.pieceOffset(index);
        return occupancy.get(local.getX() - off.getX(), local.getY() - off.getY(), local.getZ() - off.getZ());
    }

    private static Occupancy get(StructureTemplateManager templates, ResourceLocation template, Vec3i index) {
        var id = BigStructureManifest.pieceTemplateId(template, index);
        return CACHE.computeIfAbsent(id, i -> templates.get(i).map(t -> Occupancy.of(t.save(new CompoundTag())))).orElse(null);
    }

    public record Occupancy(int sx, int sy, int sz, BitSet bits) {
        static Occupancy of(CompoundTag tag) {
            var sizeTag = tag.getList("size", Tag.TAG_INT);
            int sx = sizeTag.getInt(0), sy = sizeTag.getInt(1), sz = sizeTag.getInt(2);
            var palette = tag.contains("palettes") ? tag.getList("palettes", Tag.TAG_LIST).getList(0) : tag.getList("palette", Tag.TAG_COMPOUND);
            var solid = new boolean[palette.size()];
            for (int i = 0; i < palette.size(); i++)
                solid[i] = !AIR.contains(palette.getCompound(i).getString("Name"));

            var bits = new BitSet(sx * sy * sz);
            var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < blocks.size(); i++) {
                var block = blocks.getCompound(i);
                int state = block.getInt("state");
                if (state < 0 || state >= solid.length || !solid[state]) continue;
                var pos = block.getList("pos", Tag.TAG_INT);
                int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
                if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) continue;
                bits.set((y * sz + z) * sx + x);
            }
            return new Occupancy(sx, sy, sz, bits);
        }

        public boolean get(int x, int y, int z) {
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return false;
            return bits.get((y * sz + z) * sx + x);
        }
    }
}
