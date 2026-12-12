package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.block.ITickableBEBlock;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import dev.tauri.jsgcore.common.item.ITabbedItem;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class LightPillarBlock extends ExtendedLightBlock implements ITabbedItem, ITickableBEBlock {
    public static final IntegerProperty ROTATION = JSGProperties.ROTATION_PROPERTY;

    public LightPillarBlock() {
        super(Properties.of().noOcclusion());
    }


    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION);
    }

    @Override
    public @Nullable Supplier<RegistryObjectWrapper<CreativeModeTab>> getTab() {
        return null; // TODO: Implement custom tab?
    }

    @Override
    public List<Direction.Axis> getPowerExtendAxes(BlockState state, LevelReader level, BlockPos pos) {
        return List.of(Direction.Axis.Y);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pPos, BlockState pState) {
        return new LightPillarBE(pPos, pState);
    }
}
