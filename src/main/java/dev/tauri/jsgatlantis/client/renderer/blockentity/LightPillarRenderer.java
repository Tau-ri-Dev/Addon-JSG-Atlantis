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

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class LightPillarRenderer implements BlockEntityRenderer<LightPillarBE> {
    public LightPillarRenderer(BlockEntityRendererProvider.Context ignored) {
    }

    @Override
    public void render(LightPillarBE be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        var level = be.getLevel();
        if (level == null) return;
        var lit = be.isLit();
        var blockState = level.getBlockState(be.getBlockPos());
        if (!(blockState.getBlock() instanceof LightPillarBlock lightPillarBlock)) return;
        var baseModels = lightPillarBlock.getPillarBase(blockState);

        var rotation = level.getBlockState(be.getBlockPos()).getOptionalValue(JSGProperties.ROTATION_PROPERTY).orElse(0) * -22.5f;
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);

        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        baseModels.forEach(base -> base.bindTexture().render(poseStack, bufferSource, light, overlay));

        if (!(blockState.getBlock() instanceof SegmentsLightPillarBlock segmentsLightPillarBlock)) {
            poseStack.popPose();
            return;
        }

        for (var dir : Direction.values()) {
            if (dir.getAxis() == Direction.Axis.Y) continue;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YN.rotationDegrees(SegmentsLightPillarBlock.getSideAngle(dir)));
            segmentsLightPillarBlock.getLightSegments(dir).forEach(segment -> {
                var isLit = segment.litUpPredicate().test(be.getSidePattern(dir), lit);
                var model = segment.modelSupplier().apply(isLit);
                model.bindTexture().render(poseStack, bufferSource, light, overlay, isLit);
            });
            poseStack.popPose();
        }

        poseStack.popPose();
    }
}
