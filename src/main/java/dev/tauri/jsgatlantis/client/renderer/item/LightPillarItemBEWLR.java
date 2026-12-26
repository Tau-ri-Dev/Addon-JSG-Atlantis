package dev.tauri.jsgatlantis.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tauri.jsgatlantis.client.renderer.blockentity.LightPillarRenderer;
import dev.tauri.jsgatlantis.common.item.LightPillarItem;
import dev.tauri.jsgcore.client.renderer.AbstractItemBEWLR;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class LightPillarItemBEWLR extends AbstractItemBEWLR {
    @Override
    public void renderItem(ItemStack itemStack, ItemDisplayContext itemDisplayContext, PoseStack poseStack, MultiBufferSource multiBufferSource, int light, int overlay, float partialTick) {
        if (!(itemStack.getItem() instanceof LightPillarItem lightPillarItem)) return;
        var block = lightPillarItem.getBlock();
        var blockState = block.defaultBlockState();
        poseStack.pushPose();
        if (itemDisplayContext == ItemDisplayContext.GUI) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(-45));
            poseStack.translate(-0.25, -0.25, 0);
        }
        if (itemDisplayContext.firstPerson() || itemDisplayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || itemDisplayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            poseStack.translate(0, -1, 0.8);
        }
        if(itemDisplayContext == ItemDisplayContext.GROUND){
            poseStack.scale(0.5f, 0.5f, 0.5f);
        }
        LightPillarRenderer.renderStripByStrip(poseStack, multiBufferSource, light, overlay, blockState, false, dir -> 0);
        poseStack.popPose();
    }

    @Override
    public boolean renderHands(ItemDisplayContext itemDisplayContext) {
        return false;
    }
}
