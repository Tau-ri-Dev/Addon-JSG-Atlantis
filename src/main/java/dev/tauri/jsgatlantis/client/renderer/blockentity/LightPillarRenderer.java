package dev.tauri.jsgatlantis.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tauri.jsgatlantis.common.block.LightPillarBlock;
import dev.tauri.jsgatlantis.common.block.SegmentsLightPillarBlock;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Function;

@ParametersAreNonnullByDefault
public class LightPillarRenderer implements BlockEntityRenderer<LightPillarBE> {
    public LightPillarRenderer(BlockEntityRendererProvider.Context ignored) {
    }

    @Override
    public void render(LightPillarBE be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        var level = be.getLevel();
        if (level == null) return;
        var blockState = level.getBlockState(be.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        render(poseStack, bufferSource, light, overlay, blockState, be.isLit(), be::getSidePattern);
        poseStack.popPose();
    }

    /**
     * Renders the light pillar models
     * @param poseStack
     * @param bufferSource
     * @param light
     * @param overlay
     * @param blockState
     * @param globalLit
     * @param patternGetter
     */
    public static void render(PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay, BlockState blockState, boolean globalLit, Function<Direction, Integer> patternGetter) {
        if (!(blockState.getBlock() instanceof LightPillarBlock lightPillarBlock)) return;
        var rotation = blockState.getOptionalValue(JSGProperties.ROTATION_PROPERTY).orElse(0) * -22.5f;
        var baseModels = lightPillarBlock.getPillarBase(blockState);

        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        baseModels.forEach(base -> base.bindTexture().render(poseStack, bufferSource, light, overlay));

        if (!(blockState.getBlock() instanceof SegmentsLightPillarBlock segmentsLightPillarBlock))
            return;

        for (var dir : Direction.values()) {
            if (dir.getAxis() == Direction.Axis.Y) continue;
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
