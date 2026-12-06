package dev.tauri.jsgatlantis.bigstructure.job;

import dev.tauri.jsgatlantis.bigstructure.BigStructureManifest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * A copy of the blocks, block entities and entities of one piece region, taken on the server thread, that can be
 * turned into a structure template (same format as {@code StructureTemplate.fillFromWorld} + {@code save}) on any
 * thread.
 * <p>
 * Taking the snapshot only copies the chunk sections' paletted containers and serializes the block entities /
 * entities in the region, which is cheap; iterating every block, building the template and compressing it is done
 * off-thread by {@link #build()}.
 */
public final class PieceSnapshot {
    private static final Block IGNORED = Blocks.STRUCTURE_VOID;

    private final BlockPos min;
    private final Vec3i size;
    /**
     * Copied sections by chunk (packed chunk pos) and section index relative to the region's lowest section.
     */
    private final Map<Long, PalettedContainer<BlockState>[]> sections = new HashMap<>();
    private final Map<BlockPos, CompoundTag> blockEntities = new HashMap<>();
    private final ListTag entities = new ListTag();

    @SuppressWarnings("unchecked")
    private PieceSnapshot(ServerLevel level, BlockPos min, Vec3i size, boolean includeEntities) {
        this.min = min;
        this.size = size;
        var max = min.offset(size).offset(-1, -1, -1);
        int minSectionY = level.getSectionIndex(min.getY());
        int maxSection = level.getSectionIndex(max.getY());
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) throw new IllegalStateException("Chunk " + cx + ", " + cz + " is not loaded");
                var copies = (PalettedContainer<BlockState>[]) new PalettedContainer[maxSection - minSectionY + 1];
                for (int s = minSectionY; s <= maxSection; s++) {
                    if (s < 0 || s >= chunk.getSectionsCount()) continue;
                    var section = chunk.getSection(s);
                    if (!section.hasOnlyAir()) copies[s - minSectionY] = section.getStates().copy();
                }
                sections.put(ChunkPosLong.of(cx, cz), copies);
                copyBlockEntities(chunk, max);
            }
        }
        if (includeEntities) copyEntities(level, max);
    }

    /**
     * Must be called on the server thread with all chunks of the region loaded.
     */
    public static PieceSnapshot take(ServerLevel level, BlockPos min, Vec3i size, boolean includeEntities) {
        return new PieceSnapshot(level, min, size, includeEntities);
    }

    private void copyBlockEntities(LevelChunk chunk, BlockPos max) {
        for (var entry : chunk.getBlockEntities().entrySet()) {
            var pos = entry.getKey();
            if (pos.getX() < min.getX() || pos.getY() < min.getY() || pos.getZ() < min.getZ()
                    || pos.getX() > max.getX() || pos.getY() > max.getY() || pos.getZ() > max.getZ())
                continue;
            blockEntities.put(pos.immutable(), entry.getValue().saveWithId());
        }
    }

    private void copyEntities(ServerLevel level, BlockPos max) {
        var box = new AABB(min, max.offset(1, 1, 1));
        for (Entity entity : level.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player))) {
            double x = entity.getX() - min.getX(), y = entity.getY() - min.getY(), z = entity.getZ() - min.getZ();
            var nbt = new CompoundTag();
            entity.save(nbt);
            var blockPos = entity instanceof Painting painting ? painting.getPos().subtract(min) : BlockPos.containing(x, y, z);
            var tag = new CompoundTag();
            tag.put("pos", doubles(x, y, z));
            tag.put("blockPos", ints(blockPos.getX(), blockPos.getY(), blockPos.getZ()));
            tag.put("nbt", nbt);
            entities.add(tag);
        }
    }

    private BlockState stateAt(PalettedContainer<BlockState>[] copies, int x, int y, int z) {
        int index = (y >> 4) - (min.getY() >> 4);
        if (index < 0 || index >= copies.length || copies[index] == null) return Blocks.AIR.defaultBlockState();
        return copies[index].get(x & 15, y & 15, z & 15);
    }

    /**
     * Builds the piece template. Safe to call on any thread.
     */
    public Built build() {
        // same order as StructureTemplate.fillFromWorld: full blocks, then special shapes, then block entities,
        // each sorted by y, x, z (the loop order below)
        var normal = new ArrayList<BlockInfo>();
        var special = new ArrayList<BlockInfo>();
        var withNbt = new ArrayList<BlockInfo>();
        boolean empty = entities.isEmpty();
        var jigsaws = new ArrayList<BigStructureManifest.JigsawInfo>();
        var shapeCache = new IdentityHashMap<BlockState, Boolean>();

        for (int y = 0; y < size.getY(); y++) {
            for (int x = 0; x < size.getX(); x++) {
                for (int z = 0; z < size.getZ(); z++) {
                    int wx = min.getX() + x, wy = min.getY() + y, wz = min.getZ() + z;
                    var copies = sections.get(ChunkPosLong.of(wx >> 4, wz >> 4));
                    var state = copies == null ? Blocks.AIR.defaultBlockState() : stateAt(copies, wx, wy, wz);
                    if (state.is(IGNORED)) continue;
                    if (!state.isAir()) empty = false;
                    var local = new BlockPos(x, y, z);
                    var nbt = blockEntities.get(new BlockPos(wx, wy, wz));
                    var info = new BlockInfo(local, state, nbt);
                    if (nbt != null) {
                        withNbt.add(info);
                        if (state.is(Blocks.JIGSAW))
                            jigsaws.add(BigStructureManifest.JigsawInfo.fromNbt(local, state, nbt));
                    } else if (shapeCache.computeIfAbsent(state, PieceSnapshot::isFullBlock)) {
                        normal.add(info);
                    } else {
                        special.add(info);
                    }
                }
            }
        }
        if (empty) return new Built(null, List.of());

        var palette = new IdentityHashMap<BlockState, Integer>();
        var paletteTag = new ListTag();
        var blocksTag = new ListTag();
        for (var list : List.of(normal, special, withNbt)) {
            for (var info : list) {
                int id = palette.computeIfAbsent(info.state(), s -> {
                    paletteTag.add(NbtUtils.writeBlockState(s));
                    return paletteTag.size() - 1;
                });
                var tag = new CompoundTag();
                tag.put("pos", ints(info.pos().getX(), info.pos().getY(), info.pos().getZ()));
                tag.putInt("state", id);
                if (info.nbt() != null) tag.put("nbt", info.nbt());
                blocksTag.add(tag);
            }
        }
        var tag = new CompoundTag();
        tag.put("blocks", blocksTag);
        tag.put("palette", paletteTag);
        tag.put("entities", entities);
        tag.put("size", ints(size.getX(), size.getY(), size.getZ()));
        return new Built(NbtUtils.addCurrentDataVersion(tag), jigsaws);
    }

    private static boolean isFullBlock(BlockState state) {
        return !state.getBlock().hasDynamicShape() && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static ListTag ints(int... values) {
        var list = new ListTag();
        for (int v : values) list.add(IntTag.valueOf(v));
        return list;
    }

    private static ListTag doubles(double... values) {
        var list = new ListTag();
        for (double v : values) list.add(DoubleTag.valueOf(v));
        return list;
    }

    private record BlockInfo(BlockPos pos, BlockState state, @Nullable CompoundTag nbt) {
    }

    /**
     * @param tag     template NBT, or null if the piece contains nothing but air / structure void
     * @param jigsaws jigsaw blocks in the piece, positions local to the piece
     */
    public record Built(@Nullable CompoundTag tag, List<BigStructureManifest.JigsawInfo> jigsaws) {
    }

    private static final class ChunkPosLong {
        static long of(int x, int z) {
            return (long) x & 0xFFFFFFFFL | ((long) z & 0xFFFFFFFFL) << 32;
        }
    }
}
