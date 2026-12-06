package dev.tauri.jsgatlantis.bigstructure.block;

import dev.tauri.jsgatlantis.bigstructure.BigStructureDefinition;
import dev.tauri.jsgatlantis.bigstructure.BigStructurePlacer;
import dev.tauri.jsgatlantis.bigstructure.ManifestLoader;
import dev.tauri.jsgatlantis.bigstructure.StructureInstance;
import dev.tauri.jsgatlantis.bigstructure.job.BigStructureJobs;
import dev.tauri.jsgatlantis.bigstructure.job.ExportJob;
import dev.tauri.jsgatlantis.bigstructure.job.PlacementJob;
import dev.tauri.jsgcore.common.packet.packets.PositionedPacket;
import dev.tauri.jsgcore.mapping.JSGMapping;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.network.NetworkEvent;

/**
 * Client → server: new settings of a Big Structure Block and an optional action.
 */
public class BigStructureBlockPacket extends PositionedPacket {
    public enum Action {UPDATE, SAVE, LOAD}

    private Action action;
    private String name;
    private BlockPos offset;
    private Vec3i size;
    private Vec3i pieceSize;
    private boolean includeEntities;
    private boolean showBoundingBox;

    public BigStructureBlockPacket(BlockPos pos, Action action, String name, BlockPos offset, Vec3i size, Vec3i pieceSize,
                                   boolean includeEntities, boolean showBoundingBox) {
        super(pos);
        this.action = action;
        this.name = name;
        this.offset = offset;
        this.size = size;
        this.pieceSize = pieceSize;
        this.includeEntities = includeEntities;
        this.showBoundingBox = showBoundingBox;
    }

    public BigStructureBlockPacket(FriendlyByteBuf buf) {
        super(buf);
    }

    @Override
    public void toBytes(FriendlyByteBuf buf) {
        super.toBytes(buf);
        buf.writeEnum(action);
        buf.writeUtf(name, 256);
        buf.writeBlockPos(offset);
        writeVec(buf, size);
        writeVec(buf, pieceSize);
        buf.writeBoolean(includeEntities);
        buf.writeBoolean(showBoundingBox);
    }

    @Override
    public void fromBytes(FriendlyByteBuf buf) {
        super.fromBytes(buf);
        action = buf.readEnum(Action.class);
        name = buf.readUtf(256);
        offset = buf.readBlockPos();
        size = readVec(buf);
        pieceSize = readVec(buf);
        includeEntities = buf.readBoolean();
        showBoundingBox = buf.readBoolean();
    }

    private static void writeVec(FriendlyByteBuf buf, Vec3i v) {
        buf.writeVarInt(v.getX());
        buf.writeVarInt(v.getY());
        buf.writeVarInt(v.getZ());
    }

    private static Vec3i readVec(FriendlyByteBuf buf) {
        return new Vec3i(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public void handle(NetworkEvent.Context ctx) {
        ctx.setPacketHandled(true);
        ServerPlayer player = ctx.getSender();
        ctx.enqueueWork(() -> {
            if (player == null || !player.canUseGameMasterBlocks()) return;
            var level = player.serverLevel();
            if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > 64 * 64) return;
            if (!(level.getBlockEntity(pos) instanceof BigStructureBlockEntity be)) return;
            be.applySettings(name, offset, size, pieceSize, includeEntities, showBoundingBox);
            if (action == Action.UPDATE) return;

            if (name.isBlank()) {
                player.sendSystemMessage(Component.literal("Set a structure name first"));
                return;
            }
            ResourceLocation template;
            try {
                template = JSGMapping.rl(name);
            } catch (ResourceLocationException e) {
                player.sendSystemMessage(Component.literal("Invalid structure name: " + name));
                return;
            }
            var region = be.getRegion();
            if (action == Action.SAVE) {
                var job = new ExportJob(level, template, new BlockPos(region.minX(), region.minY(), region.minZ()),
                        be.getSize(), be.getPieceSize(), be.isIncludeEntities(), player::sendSystemMessage);
                BigStructureJobs.submit(job);
            } else {
                ManifestLoader.invalidate(template);
                var manifest = ManifestLoader.get(level.getServer(), template);
                if (manifest.isEmpty()) {
                    player.sendSystemMessage(Component.literal("Big structure " + template + " not found"));
                    return;
                }
                var instance = new StructureInstance(template, BigStructureDefinition.commandOnly(template), manifest.get(),
                        new BlockPos(region.minX(), region.minY(), region.minZ()), Rotation.NONE);
                BigStructureJobs.submit(new PlacementJob(level, instance, BigStructurePlacer.Mode.EDIT, player::sendSystemMessage));
                var s = manifest.get().size();
                be.applySettings(name, offset, s, manifest.get().pieceSize(), includeEntities, showBoundingBox);
            }
        });
    }
}
