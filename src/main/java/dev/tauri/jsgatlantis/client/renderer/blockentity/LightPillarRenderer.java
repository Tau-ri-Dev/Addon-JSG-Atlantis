package dev.tauri.jsgatlantis.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tauri.jsgatlantis.client.AtlantisModels;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.common.blockstate.JSGProperties;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class LightPillarRenderer implements BlockEntityRenderer<LightPillarBE> {
    public LightPillarRenderer(BlockEntityRendererProvider.Context ignored) {
    }

    @Override
    public void render(LightPillarBE be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        var lit = be.isLit();
        var level = be.getLevel();
        if (level == null) return;
        var rotation = level.getBlockState(be.getBlockPos()).getOptionalValue(JSGProperties.ROTATION_PROPERTY).orElse(0) * -22.5f;
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        AtlantisModels.CIRCULAR_LIGHT_PILLAR_BASE.bindTexture().render(poseStack, bufferSource, light, overlay);
        if (lit)
            AtlantisModels.CIRCULAR_LIGHT_PILLAR_LIGHTS_ON.bindTexture().render(poseStack, bufferSource, light, overlay, true);
        else
            AtlantisModels.CIRCULAR_LIGHT_PILLAR_LIGHTS_OFF.bindTexture().render(poseStack, bufferSource, light, overlay);
        poseStack.popPose();
    }
}
