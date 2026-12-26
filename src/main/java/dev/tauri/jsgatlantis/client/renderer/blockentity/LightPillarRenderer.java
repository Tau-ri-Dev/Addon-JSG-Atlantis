package dev.tauri.jsgatlantis.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.block.LightPillarBlock;
import dev.tauri.jsgatlantis.common.block.SegmentsLightPillarBlock;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Renders light pillars.
 * <p>
 * A pillar is made of a base model and of light strips on each of its four sides. Drawing every strip separately is slow
 * (a pillar with three segments has 12 strips), so the strips of all sides are merged into one model per texture,
 * see {@link MergedPillarModels}. The strip by strip drawing in {@link #renderStripByStrip} is used by the item renderer
 * and as a fallback.
 */
@ParametersAreNonnullByDefault
public class LightPillarRenderer implements BlockEntityRenderer<LightPillarBE> {
    /**
     * Horizontal sides, the index of each is {@link Direction#get2DDataValue()}.
     */
    static final Direction[] SIDES = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};

    /**
     * Rotation which turns a model drawn on the north side to each of {@link #SIDES}.
     */
    static final Quaternionf[] SIDE_ROTATIONS = new Quaternionf[SIDES.length];

    static {
        for (var i = 0; i < SIDE_ROTATIONS.length; i++) {
            SIDE_ROTATIONS[i] = Axis.YN.rotationDegrees(SegmentsLightPillarBlock.getSideAngle(SIDES[i]));
        }
    }

    /**
     * Models of one kind of pillar. They never change, so they are asked for only once per block.
     *
     * @param base          models of the pillar itself
     * @param stripsBySides light strips of each side, in the order of {@link #SIDES}
     */
    record PillarModels(List<AtlantisModels> base, List<List<SegmentsLightPillarBlock.LightSegment>> stripsBySides) {
    }

    private static final Map<Block, PillarModels> MODELS_BY_BLOCK = new HashMap<>();

    static PillarModels getModels(LightPillarBlock block, BlockState state) {
        return MODELS_BY_BLOCK.computeIfAbsent(block, ignored -> {
            var stripsBySides = new ArrayList<List<SegmentsLightPillarBlock.LightSegment>>();
            for (var side : SIDES)
                stripsBySides.add(block instanceof SegmentsLightPillarBlock segments ? segments.getLightSegments(side) : List.of());
            return new PillarModels(block.getPillarBase(state), stripsBySides);
        });
    }

    public LightPillarRenderer(BlockEntityRendererProvider.Context ignored) {
    }

    @Override
    public void render(LightPillarBE be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        var level = be.getLevel();
        if (level == null) return;
        var blockState = level.getBlockState(be.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(blockState.getOptionalValue(JSGProperties.ROTATION_PROPERTY).orElse(0) * -22.5f));
        if (renderMerged(be, poseStack, bufferSource, light, overlay, blockState)) {
            poseStack.popPose();
            return;
        }
        renderStripByStrip(poseStack, bufferSource, light, overlay, blockState, be.isLit(), be::getSidePattern);
        poseStack.popPose();
    }

    /**
     * Draws the base and the merged light strips of all sides (3 draw calls).
     *
     * @return false if nothing was drawn, because the merged model could not be created
     */
    private static boolean renderMerged(LightPillarBE be, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay, BlockState state) {
        if (!(state.getBlock() instanceof LightPillarBlock lightPillarBlock)) return true;
        var models = getModels(lightPillarBlock, state);
        var merged = MergedPillarModels.get(lightPillarBlock, models.stripsBySides(), be, be.isLit());
        if (merged == null) return false;

        for (var base : models.base())
            base.bindTexture().render(poseStack, bufferSource, light, overlay);
        if (merged.unlitStrips() != null)
            merged.unlitStrips().bindTexture().render(poseStack, bufferSource, light, overlay, false);
        if (merged.litStrips() != null)
            merged.litStrips().bindTexture().render(poseStack, bufferSource, light, overlay, true);

        return true;
    }

    /**
     * Draws the base and every light strip as a separate model. Slower than {@link #renderMerged}, but it needs no preparation.
     * The pose stack has to be moved to the center of the block bottom already.
     *
     * @param globalLit     whether the pillar is powered
     * @param patternGetter returns which segments are enabled on a side (one bit per segment)
     */
    public static void renderStripByStrip(PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay, BlockState blockState, boolean globalLit, Function<Direction, Integer> patternGetter) {
        if (!(blockState.getBlock() instanceof LightPillarBlock lightPillarBlock)) return;
        lightPillarBlock.getPillarBase(blockState).forEach(base -> base.bindTexture().render(poseStack, bufferSource, light, overlay));

        if (!(blockState.getBlock() instanceof SegmentsLightPillarBlock segmentsLightPillarBlock))
            return;

        for (var dir : SIDES) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YN.rotationDegrees(SegmentsLightPillarBlock.getSideAngle(dir)));
            segmentsLightPillarBlock.getLightSegments(dir).forEach(segment -> {
                var isLit = segment.litUpPredicate().test(patternGetter.apply(dir), globalLit);
                var model = segment.modelSupplier().apply(isLit);
                model.bindTexture().render(poseStack, bufferSource, light, overlay, isLit);
            });
            poseStack.popPose();
        }
    }
}
