package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgcore.mapping.JSGMapping;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Describes a big structure split into a 3D grid of pieces.
 * <p>
 * Stored as {@code manifest.json} next to the piece files. A piece at grid index (ix, iy, iz) is the template
 * {@code <template>/piece_<ix>_<iy>_<iz>} and covers local blocks starting at {@code (ix, iy, iz) * pieceSize}.
 * Pieces at the far edges may be smaller than {@code pieceSize}. Pieces that were completely empty when saved are
 * not listed in {@link #pieces()} and are never loaded.
 *
 * @param size      size of the whole structure in blocks
 * @param pieceSize nominal size of one piece in blocks
 * @param pieces    grid indices of pieces that exist
 * @param jigsaws   every jigsaw block of the structure, in whole-structure local coordinates
 */
public record BigStructureManifest(Vec3i size, Vec3i pieceSize, List<Vec3i> pieces, List<JigsawInfo> jigsaws) {
    public static final int FORMAT_VERSION = 1;

    public static final Codec<BigStructureManifest> CODEC = RecordCodecBuilder.create(i -> i.group(
            Vec3i.CODEC.fieldOf("size").forGetter(BigStructureManifest::size),
            Vec3i.CODEC.fieldOf("piece_size").forGetter(BigStructureManifest::pieceSize),
            Vec3i.CODEC.listOf().fieldOf("pieces").forGetter(BigStructureManifest::pieces),
            JigsawInfo.CODEC.listOf().optionalFieldOf("jigsaws", List.of()).forGetter(BigStructureManifest::jigsaws)
    ).apply(i, BigStructureManifest::new));

    public BigStructureManifest {
        if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1)
            throw new IllegalArgumentException("Big structure size must be positive: " + size);
        if (pieceSize.getX() < 1 || pieceSize.getY() < 1 || pieceSize.getZ() < 1)
            throw new IllegalArgumentException("Big structure piece size must be positive: " + pieceSize);
        pieces = List.copyOf(pieces);
        jigsaws = List.copyOf(jigsaws);
    }

    public Vec3i gridCount() {
        return new Vec3i(
                ceilDiv(size.getX(), pieceSize.getX()),
                ceilDiv(size.getY(), pieceSize.getY()),
                ceilDiv(size.getZ(), pieceSize.getZ()));
    }

    /**
     * @return local offset of the piece's first block inside the whole structure
     */
    public BlockPos pieceOffset(Vec3i index) {
        return new BlockPos(index.getX() * pieceSize.getX(), index.getY() * pieceSize.getY(), index.getZ() * pieceSize.getZ());
    }

    /**
     * @return real size of the piece (edge pieces can be smaller than {@link #pieceSize()})
     */
    public Vec3i pieceRealSize(Vec3i index) {
        var off = pieceOffset(index);
        return new Vec3i(
                Math.min(pieceSize.getX(), size.getX() - off.getX()),
                Math.min(pieceSize.getY(), size.getY() - off.getY()),
                Math.min(pieceSize.getZ(), size.getZ() - off.getZ()));
    }

    public Set<Vec3i> pieceSet() {
        return new HashSet<>(pieces);
    }

    public static ResourceLocation pieceTemplateId(ResourceLocation base, Vec3i index) {
        return base.withSuffix("/piece_" + index.getX() + "_" + index.getY() + "_" + index.getZ());
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    /**
     * A jigsaw block of the big structure.
     *
     * @param pos         local position inside the whole structure
     * @param orientation orientation of the jigsaw block (front + top)
     */
    public record JigsawInfo(BlockPos pos, FrontAndTop orientation, ResourceLocation pool, ResourceLocation name,
                             ResourceLocation target, String joint, String finalState) {
        public static final Codec<FrontAndTop> ORIENTATION_CODEC = Codec.STRING.xmap(
                s -> {
                    for (var o : FrontAndTop.values())
                        if (o.getSerializedName().equals(s)) return o;
                    throw new IllegalArgumentException("Unknown jigsaw orientation: " + s);
                },
                FrontAndTop::getSerializedName);

        public static final Codec<JigsawInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(JigsawInfo::pos),
                ORIENTATION_CODEC.fieldOf("orientation").forGetter(JigsawInfo::orientation),
                ResourceLocation.CODEC.fieldOf("pool").forGetter(JigsawInfo::pool),
                ResourceLocation.CODEC.fieldOf("name").forGetter(JigsawInfo::name),
                ResourceLocation.CODEC.fieldOf("target").forGetter(JigsawInfo::target),
                Codec.STRING.optionalFieldOf("joint", "rollable").forGetter(JigsawInfo::joint),
                Codec.STRING.optionalFieldOf("final_state", "minecraft:air").forGetter(JigsawInfo::finalState)
        ).apply(i, JigsawInfo::new));

        public JigsawInfo offset(net.minecraft.core.Vec3i offset) {
            return new JigsawInfo(pos.offset(offset), orientation, pool, name, target, joint, finalState);
        }

        public BlockState state(Rotation rotation) {
            return Blocks.JIGSAW.defaultBlockState().setValue(JigsawBlock.ORIENTATION, orientation).rotate(rotation);
        }

        /**
         * @return the same NBT layout the vanilla jigsaw block entity uses, so vanilla helpers can read it
         */
        public CompoundTag toNbt() {
            var tag = new CompoundTag();
            tag.putString("pool", pool.toString());
            tag.putString("name", name.toString());
            tag.putString("target", target.toString());
            tag.putString("joint", joint);
            tag.putString("final_state", finalState);
            return tag;
        }

        public static JigsawInfo fromNbt(BlockPos localPos, BlockState state, CompoundTag tag) {
            return new JigsawInfo(localPos, state.getValue(JigsawBlock.ORIENTATION),
                    JSGMapping.rl(tag.getString("pool")),
                    JSGMapping.rl(tag.getString("name")),
                    JSGMapping.rl(tag.getString("target")),
                    tag.contains("joint") ? tag.getString("joint") : "rollable",
                    tag.contains("final_state") ? tag.getString("final_state") : "minecraft:air");
        }
    }
}
