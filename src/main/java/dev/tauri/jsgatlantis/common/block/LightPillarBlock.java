package dev.tauri.jsgatlantis.common.block;

import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgatlantis.common.item.LightPillarItem;
import dev.tauri.jsgatlantis.common.util.CachedSupplier;
import dev.tauri.jsgcore.common.block.ITickableBEBlock;
import dev.tauri.jsgcore.common.block.util.IItemBlock;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import dev.tauri.jsgcore.common.helper.BlockPosHelper;
import dev.tauri.jsgcore.common.item.ITabbedItem;
import dev.tauri.jsgcore.common.item.JSGBlockItem;
import dev.tauri.jsgcore.common.registry.CoreTabs;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import dev.tauri.jsgcore.common.util.math.MathHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("deprecation")
public class LightPillarBlock extends ExtendedLightBlock implements ITabbedItem, ITickableBEBlock, IItemBlock {
    public static final IntegerProperty ROTATION = JSGProperties.ROTATION_PROPERTY;
    public static final CachedSupplier<List<AtlantisModels>> BASE_MODELS = new CachedSupplier<>(() -> List.of(AtlantisModels.CIRCULAR_LIGHT_PILLAR_BASE));

    public LightPillarBlock() {
        super(Properties.of().noOcclusion());
        registerDefaultState(defaultBlockState().setValue(ROTATION, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROTATION);
    }

    @Override
    @ParametersAreNonnullByDefault
    public BlockState rotate(BlockState blockState, Rotation rotation) {
        return blockState.setValue(ROTATION, BlockPosHelper.rotateDHDDir(blockState.getValue(ROTATION), rotation));
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState pState, BlockGetter world, BlockPos pPos) {
        return getCollisionShape(pState, world, pPos, CollisionContext.empty());
    }

    @Override
    public VoxelShape getShape(BlockState pState, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
        return Shapes.box(0.2, 0, 0.2, 0.8, 1, 0.8);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = defaultBlockState();
        var level = ctx.getLevel();
        var pos = ctx.getClickedPos();
        var player = ctx.getPlayer();
        if (player != null) {
            int facing = MathHelper.floor((double) (player.getYHeadRot() * 16.0F / 360.0F) + 0.5D) & 0x0F;
            state = state.setValue(ROTATION, facing);
        }
        return state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    @Override
    public @Nullable Supplier<RegistryObjectWrapper<CreativeModeTab>> getTab() {
        return () -> CoreTabs.TAB_BUILDING_BLOCKS;
    }

    @Override
    public List<Direction.Axis> getPowerExtendAxes(BlockState state, LevelReader level, BlockPos pos) {
        return List.of(Direction.Axis.Y);
    }

    @Override
    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pPos, BlockState pState) {
        return new LightPillarBE(pPos, pState);
    }

    @Override
    public JSGBlockItem getItemBlock() {
        return new LightPillarItem(this, new Item.Properties(), this.getTabs());
    }

    @Override
    public boolean isSameLight(BlockState state) {
        return state.getBlock() instanceof LightPillarBlock;
    }

    /**
     *
     * @param state the current block state of the block
     * @return list of all base pillar models
     */
    public List<AtlantisModels> getPillarBase(BlockState state) {
        return BASE_MODELS.get();
    }
}
