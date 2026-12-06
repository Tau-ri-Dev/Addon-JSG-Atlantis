package dev.tauri.jsgatlantis.bigstructure.client;

import dev.tauri.jsgatlantis.bigstructure.BigStructures;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockEntity;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Settings screen of the Big Structure Block.
 */
@OnlyIn(Dist.CLIENT)
public class BigStructureScreen extends Screen {
    private final BigStructureBlockEntity be;
    private EditBox name;
    private final EditBox[] offset = new EditBox[3];
    private final EditBox[] size = new EditBox[3];
    private final EditBox[] pieceSize = new EditBox[3];
    private CycleButton<Boolean> includeEntities;
    private CycleButton<Boolean> showBox;

    public BigStructureScreen(BigStructureBlockEntity be) {
        super(Component.translatable("gui.jsg_bigstructure.title"));
        this.be = be;
    }

    @Override
    protected void init() {
        int left = width / 2 - 152;
        name = new EditBox(font, left, 40, 304, 20, Component.translatable("gui.jsg_bigstructure.name"));
        name.setMaxLength(128);
        name.setValue(be.getTemplateName());
        addRenderableWidget(name);

        createVecRow(offset, 80, be.getOffset());
        createVecRow(size, 120, be.getSize());
        createVecRow(pieceSize, 160, be.getPieceSize());

        includeEntities = addRenderableWidget(CycleButton.onOffBuilder(be.isIncludeEntities())
                .create(left, 190, 150, 20, Component.translatable("gui.jsg_bigstructure.include_entities")));
        showBox = addRenderableWidget(CycleButton.onOffBuilder(be.isShowBoundingBox())
                .create(left + 154, 190, 150, 20, Component.translatable("gui.jsg_bigstructure.show_box")));

        addRenderableWidget(Button.builder(Component.translatable("gui.jsg_bigstructure.save"), b -> send(BigStructureBlockPacket.Action.SAVE))
                .bounds(left, 220, 74, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.jsg_bigstructure.load"), b -> send(BigStructureBlockPacket.Action.LOAD))
                .bounds(left + 77, 220, 74, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> send(BigStructureBlockPacket.Action.UPDATE))
                .bounds(left + 154, 220, 74, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 231, 220, 73, 20).build());
        setInitialFocus(name);
    }

    private void createVecRow(EditBox[] boxes, int y, Vec3i value) {
        int left = width / 2 - 152;
        int[] v = {value.getX(), value.getY(), value.getZ()};
        for (int i = 0; i < 3; i++) {
            boxes[i] = new EditBox(font, left + i * 104, y, 96, 20, Component.literal("xyz".substring(i, i + 1)));
            boxes[i].setMaxLength(6);
            boxes[i].setValue(Integer.toString(v[i]));
            boxes[i].setFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d+"));
            addRenderableWidget(boxes[i]);
        }
    }

    private static int parse(EditBox box, int fallback) {
        try {
            return Integer.parseInt(box.getValue());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Vec3i readVec(EditBox[] boxes, Vec3i fallback) {
        return new Vec3i(parse(boxes[0], fallback.getX()), parse(boxes[1], fallback.getY()), parse(boxes[2], fallback.getZ()));
    }

    private void send(BigStructureBlockPacket.Action action) {
        BigStructures.network().sendToServer(new BigStructureBlockPacket(be.getBlockPos(), action, name.getValue().trim(),
                new BlockPos(readVec(offset, be.getOffset())), readVec(size, be.getSize()), readVec(pieceSize, be.getPieceSize()),
                includeEntities.getValue(), showBox.getValue()));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int left = width / 2 - 152;
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        g.drawString(font, Component.translatable("gui.jsg_bigstructure.name"), left, 30, 0xA0A0A0);
        g.drawString(font, Component.translatable("gui.jsg_bigstructure.offset"), left, 70, 0xA0A0A0);
        g.drawString(font, Component.translatable("gui.jsg_bigstructure.size"), left, 110, 0xA0A0A0);
        g.drawString(font, Component.translatable("gui.jsg_bigstructure.piece_size"), left, 150, 0xA0A0A0);
        var s = readVec(size, be.getSize());
        var p = readVec(pieceSize, be.getPieceSize());
        if (p.getX() > 0 && p.getY() > 0 && p.getZ() > 0) {
            int pieces = ((s.getX() + p.getX() - 1) / p.getX()) * ((s.getY() + p.getY() - 1) / p.getY()) * ((s.getZ() + p.getZ() - 1) / p.getZ());
            g.drawString(font, Component.translatable("gui.jsg_bigstructure.piece_count", pieces), left + 160, 150, 0xA0A0A0);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
