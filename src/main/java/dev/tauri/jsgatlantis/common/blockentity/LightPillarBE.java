package dev.tauri.jsgatlantis.common.blockentity;

import dev.tauri.jsgatlantis.common.registry.AtlantisBlockEntities;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class LightPillarBE extends LightBE {
    /**
     * Light pattern of each horizontal side, one bit per segment. All bits set (all segments on) by default.
     */
    private final int[] sidePatterns = {-1, -1, -1, -1};

    public LightPillarBE(BlockPos pPos, BlockState pBlockState) {
        super(AtlantisBlockEntities.LIGHT_PILLAR.get(), pPos, pBlockState);
    }

    public int getSidePattern(Direction side) {
        var index = side.get2DDataValue();
        if (index < 0) return 0;
        return sidePatterns[index];
    }

    public void cycleSidePattern(Direction side, int segmentCount) {
        var index = side.get2DDataValue();
        if (index < 0) return;
        sidePatterns[index] = (sidePatterns[index] + 1) & ((1 << segmentCount) - 1);
        sync();
    }

    private void sync() {
        setChanged();
        var level = getLevel();
        if (level != null)
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putIntArray("lightsSidePatterns", sidePatterns);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        var saved = tag.getIntArray("lightsSidePatterns");
        if (saved.length == sidePatterns.length)
            System.arraycopy(saved, 0, sidePatterns, 0, saved.length);

        // the client gets the patterns changed by a wrench here and has to update its own light
        var level = getLevel();
        if (level != null && level.isClientSide)
            level.getChunkSource().getLightEngine().checkBlock(getBlockPos());
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
