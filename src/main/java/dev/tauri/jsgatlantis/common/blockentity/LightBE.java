package dev.tauri.jsgatlantis.common.blockentity;

import dev.tauri.jsgatlantis.common.block.LightBlock;
import dev.tauri.jsgcore.common.blockentity.JSGBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class LightBE extends JSGBlockEntity {
    public LightBE(BlockEntityType<?> pType, BlockPos pPos, BlockState pBlockState) {
        super(pType, pPos, pBlockState);
    }

    public boolean isLit() {
        var level = getLevel();
        if (level == null) return false;
        var pos = getBlockPos();
        return level.getBlockState(pos).getOptionalValue(LightBlock.LIT).orElse(false);
    }
}
