package dev.tauri.jsgatlantis.bigstructure.block;

import dev.tauri.jsgatlantis.bigstructure.BigStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Settings of a {@link BigStructureBlock}. The region starts at {@code blockPos + offset} and has {@code size}.
 */
public class BigStructureBlockEntity extends BlockEntity {
    public static final int MAX_SIZE = 4096;
    public static final int MAX_OFFSET = 4096;
    public static final int MAX_PIECE_SIZE = 256;

    private String templateName = "";
    private BlockPos offset = new BlockPos(1, 0, 1);
    private Vec3i size = new Vec3i(96, 48, 96);
    private Vec3i pieceSize = new Vec3i(48, 48, 48);
    private boolean includeEntities = false;
    private boolean showBoundingBox = true;

    public BigStructureBlockEntity(BlockPos pos, BlockState state) {
        super(BigStructures.BLOCK_ENTITY.get(), pos, state);
    }

    public String getTemplateName() {
        return templateName;
    }

    public BlockPos getOffset() {
        return offset;
    }

    public Vec3i getSize() {
        return size;
    }

    public Vec3i getPieceSize() {
        return pieceSize;
    }

    public boolean isIncludeEntities() {
        return includeEntities;
    }

    public boolean isShowBoundingBox() {
        return showBoundingBox;
    }

    public void applySettings(String templateName, BlockPos offset, Vec3i size, Vec3i pieceSize, boolean includeEntities, boolean showBoundingBox) {
        this.templateName = templateName;
        this.offset = new BlockPos(clamp(offset.getX(), -MAX_OFFSET, MAX_OFFSET), clamp(offset.getY(), -MAX_OFFSET, MAX_OFFSET), clamp(offset.getZ(), -MAX_OFFSET, MAX_OFFSET));
        this.size = new Vec3i(clamp(size.getX(), 1, MAX_SIZE), clamp(size.getY(), 1, MAX_SIZE), clamp(size.getZ(), 1, MAX_SIZE));
        this.pieceSize = new Vec3i(clamp(pieceSize.getX(), 1, MAX_PIECE_SIZE), clamp(pieceSize.getY(), 1, MAX_PIECE_SIZE), clamp(pieceSize.getZ(), 1, MAX_PIECE_SIZE));
        this.includeEntities = includeEntities;
        this.showBoundingBox = showBoundingBox;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * @return the region in world coordinates
     */
    public BoundingBox getRegion() {
        var from = worldPosition.offset(offset);
        return new BoundingBox(from.getX(), from.getY(), from.getZ(),
                from.getX() + size.getX() - 1, from.getY() + size.getY() - 1, from.getZ() + size.getZ() - 1);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("name", templateName);
        tag.putIntArray("offset", new int[]{offset.getX(), offset.getY(), offset.getZ()});
        tag.putIntArray("size", new int[]{size.getX(), size.getY(), size.getZ()});
        tag.putIntArray("pieceSize", new int[]{pieceSize.getX(), pieceSize.getY(), pieceSize.getZ()});
        tag.putBoolean("includeEntities", includeEntities);
        tag.putBoolean("showBoundingBox", showBoundingBox);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        templateName = tag.getString("name");
        var o = tag.getIntArray("offset");
        if (o.length == 3) offset = new BlockPos(o[0], o[1], o[2]);
        var s = tag.getIntArray("size");
        if (s.length == 3) size = new Vec3i(s[0], s[1], s[2]);
        var p = tag.getIntArray("pieceSize");
        if (p.length == 3) pieceSize = new Vec3i(p[0], p[1], p[2]);
        includeEntities = tag.getBoolean("includeEntities");
        showBoundingBox = !tag.contains("showBoundingBox") || tag.getBoolean("showBoundingBox");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return AABB.of(getRegion()).minmax(new AABB(worldPosition));
    }
}
