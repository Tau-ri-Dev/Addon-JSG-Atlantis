package dev.tauri.jsgatlantis.common.blockentity;

import dev.tauri.jsgatlantis.common.registry.AtlantisBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class LightPillarBE extends LightBE {
    public LightPillarBE(BlockPos pPos, BlockState pBlockState) {
        super(AtlantisBlockEntities.LIGHT_PILLAR.get(), pPos, pBlockState);
    }
}
