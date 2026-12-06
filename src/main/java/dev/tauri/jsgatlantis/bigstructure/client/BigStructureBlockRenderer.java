package dev.tauri.jsgatlantis.bigstructure.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Draws the region of a Big Structure Block (white) and the borders of its pieces (blue).
 */
@OnlyIn(Dist.CLIENT)
public class BigStructureBlockRenderer implements BlockEntityRenderer<BigStructureBlockEntity> {
    @Override
    public void render(BigStructureBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!be.isShowBoundingBox()) return;
        var lines = buffers.getBuffer(RenderType.lines());
        var o = be.getOffset();
        var s = be.getSize();
        var p = be.getPieceSize();

        // piece grid (skip when there would be too many lines)
        int nx = (s.getX() + p.getX() - 1) / p.getX();
        int ny = (s.getY() + p.getY() - 1) / p.getY();
        int nz = (s.getZ() + p.getZ() - 1) / p.getZ();
        if ((long) nx * ny * nz <= 1024 && nx * ny * nz > 1) {
            for (int ix = 0; ix < nx; ix++)
                for (int iy = 0; iy < ny; iy++)
                    for (int iz = 0; iz < nz; iz++) {
                        double x0 = o.getX() + ix * p.getX(), y0 = o.getY() + iy * p.getY(), z0 = o.getZ() + iz * p.getZ();
                        double x1 = Math.min(x0 + p.getX(), o.getX() + s.getX());
                        double y1 = Math.min(y0 + p.getY(), o.getY() + s.getY());
                        double z1 = Math.min(z0 + p.getZ(), o.getZ() + s.getZ());
                        LevelRenderer.renderLineBox(pose, lines, x0 + 0.02, y0 + 0.02, z0 + 0.02, x1 - 0.02, y1 - 0.02, z1 - 0.02,
                                0.3F, 0.6F, 1.0F, 1.0F);
                    }
        }
        LevelRenderer.renderLineBox(pose, lines, o.getX(), o.getY(), o.getZ(),
                o.getX() + s.getX(), o.getY() + s.getY(), o.getZ() + s.getZ(), 1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override
    public boolean shouldRenderOffScreen(BigStructureBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 512;
    }
}
