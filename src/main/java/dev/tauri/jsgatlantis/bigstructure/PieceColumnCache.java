package dev.tauri.jsgatlantis.bigstructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Splits piece templates into {@value #COLUMN} x {@value #COLUMN} column sub-templates (in piece-local coordinates).
 * <p>
 * {@code StructureTemplate.placeInWorld} processes every block of a template even when only a small part lies inside
 * the target box. Placing a chunk therefore only uses the few columns that overlap it, which is several times faster
 * than placing whole pieces clipped to the chunk.
 */
public final class PieceColumnCache {
    public static final int COLUMN = 16;
    private static final Map<ResourceLocation, Optional<Columns>> CACHE = new ConcurrentHashMap<>();

    private PieceColumnCache() {
    }

    public static void clear() {
        CACHE.clear();
    }

    public static void invalidate(ResourceLocation pieceId) {
        CACHE.remove(pieceId);
    }

    @Nullable
    public static Columns get(StructureTemplateManager templates, ResourceLocation pieceId) {
        return CACHE.computeIfAbsent(pieceId, id -> templates.get(id).map(t -> split(templates, t))).orElse(null);
    }

    /**
     * @param columns  sub-templates indexed {@code [cx][cz]}, null where the column is empty
     */
    public record Columns(int countX, int countZ, StructureTemplate[][] columns) {
        @Nullable
        public StructureTemplate get(int cx, int cz) {
            return columns[cx][cz];
        }

        public static BlockPos columnOffset(int cx, int cz) {
            return new BlockPos(cx * COLUMN, 0, cz * COLUMN);
        }
    }

    private static Columns split(StructureTemplateManager templates, StructureTemplate template) {
        var tag = template.save(new CompoundTag());
        var size = template.getSize();
        int countX = Math.max(1, (size.getX() + COLUMN - 1) / COLUMN);
        int countZ = Math.max(1, (size.getZ() + COLUMN - 1) / COLUMN);

        var blocks = new ListTag[countX][countZ];
        var entities = new ListTag[countX][countZ];
        for (int x = 0; x < countX; x++)
            for (int z = 0; z < countZ; z++) {
                blocks[x][z] = new ListTag();
                entities[x][z] = new ListTag();
            }

        var blockList = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blockList.size(); i++) {
            var block = blockList.getCompound(i);
            var pos = block.getList("pos", Tag.TAG_INT);
            int x = pos.getInt(0), z = pos.getInt(2);
            int cx = Math.min(countX - 1, x / COLUMN), cz = Math.min(countZ - 1, z / COLUMN);
            var copy = block.copy();
            copy.put("pos", intList(x - cx * COLUMN, pos.getInt(1), z - cz * COLUMN));
            blocks[cx][cz].add(copy);
        }

        var entityList = tag.getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entityList.size(); i++) {
            var entity = entityList.getCompound(i);
            var blockPos = entity.getList("blockPos", Tag.TAG_INT);
            var pos = entity.getList("pos", Tag.TAG_DOUBLE);
            int bx = blockPos.getInt(0), bz = blockPos.getInt(2);
            int cx = Math.max(0, Math.min(countX - 1, bx / COLUMN)), cz = Math.max(0, Math.min(countZ - 1, bz / COLUMN));
            var copy = entity.copy();
            copy.put("blockPos", intList(bx - cx * COLUMN, blockPos.getInt(1), bz - cz * COLUMN));
            var newPos = new ListTag();
            newPos.add(net.minecraft.nbt.DoubleTag.valueOf(pos.getDouble(0) - cx * COLUMN));
            newPos.add(net.minecraft.nbt.DoubleTag.valueOf(pos.getDouble(1)));
            newPos.add(net.minecraft.nbt.DoubleTag.valueOf(pos.getDouble(2) - cz * COLUMN));
            copy.put("pos", newPos);
            entities[cx][cz].add(copy);
        }

        var result = new StructureTemplate[countX][countZ];
        for (int cx = 0; cx < countX; cx++) {
            for (int cz = 0; cz < countZ; cz++) {
                if (blocks[cx][cz].isEmpty() && entities[cx][cz].isEmpty()) continue;
                var sub = new CompoundTag();
                sub.putInt("DataVersion", tag.getInt("DataVersion"));
                var sx = Math.min(COLUMN, size.getX() - cx * COLUMN);
                var sz = Math.min(COLUMN, size.getZ() - cz * COLUMN);
                sub.put("size", intList(sx, size.getY(), sz));
                if (tag.contains("palette")) sub.put("palette", tag.get("palette"));
                if (tag.contains("palettes")) sub.put("palettes", tag.get("palettes"));
                sub.put("blocks", blocks[cx][cz]);
                sub.put("entities", entities[cx][cz]);
                result[cx][cz] = templates.readStructure(sub);
            }
        }
        return new Columns(countX, countZ, result);
    }

    private static ListTag intList(int a, int b, int c) {
        var list = new ListTag();
        list.add(IntTag.valueOf(a));
        list.add(IntTag.valueOf(b));
        list.add(IntTag.valueOf(c));
        return list;
    }

    /**
     * @return local size of a column (edge columns can be smaller)
     */
    public static Vec3i columnSize(Vec3i pieceSize, int cx, int cz) {
        return new Vec3i(Math.min(COLUMN, pieceSize.getX() - cx * COLUMN), pieceSize.getY(), Math.min(COLUMN, pieceSize.getZ() - cz * COLUMN));
    }
}
