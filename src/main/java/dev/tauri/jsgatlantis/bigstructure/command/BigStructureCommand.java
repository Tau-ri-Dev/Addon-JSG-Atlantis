package dev.tauri.jsgatlantis.bigstructure.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.tauri.jsgatlantis.bigstructure.BigStructureDefinition;
import dev.tauri.jsgatlantis.bigstructure.BigStructureLocator;
import dev.tauri.jsgatlantis.bigstructure.BigStructurePlacer;
import dev.tauri.jsgatlantis.bigstructure.BigStructureRegistry;
import dev.tauri.jsgatlantis.bigstructure.ManifestLoader;
import dev.tauri.jsgatlantis.bigstructure.StructureInstance;
import dev.tauri.jsgatlantis.bigstructure.job.BigStructureJobs;
import dev.tauri.jsgatlantis.bigstructure.job.ExportJob;
import dev.tauri.jsgatlantis.bigstructure.job.PlacementJob;
import dev.tauri.jsgcore.common.command.JSGAbstractCommand;
import dev.tauri.jsgcore.common.command.JSGCommand;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.TemplateRotationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * {@code /jsg bigstructure ...}
 * <ul>
 *     <li>{@code list} - lists definitions</li>
 *     <li>{@code place <id> [pos] [rotation]} - places a whole structure (pos = local 0,0,0)</li>
 *     <li>{@code locate <id>} - nearest naturally generated instance</li>
 *     <li>{@code load <template> [pos]} - places raw template for editing (jigsaws kept)</li>
 *     <li>{@code save <template> <from> <to> [pieceSize] [includeEntities]} - saves a region</li>
 * </ul>
 */
public class BigStructureCommand extends JSGAbstractCommand {
    private static final SuggestionProvider<CommandSourceStack> DEFINITIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggestResource(BigStructureRegistry.all().keySet(), builder);

    public BigStructureCommand(JSGCommand base) {
        super(base);
    }

    @Override
    public String getName() {
        return "bigstructure";
    }

    @Override
    public String getGeneralUsage() {
        return "bigstructure <list|place|locate|load|save> ...";
    }

    @Override
    public String getDescription() {
        return "Places, locates and saves big (multi-piece) structures";
    }

    @Override
    public ArgumentBuilder<CommandSourceStack, ?> registerArguments(ArgumentBuilder<CommandSourceStack, ?> command) {
        return command
                .then(Commands.literal("list").executes(this::list))
                .then(Commands.literal("place")
                        .then(Commands.argument("id", ResourceLocationArgument.id()).suggests(DEFINITIONS)
                                .executes(ctx -> place(ctx, BlockPos.containing(ctx.getSource().getPosition()), Rotation.NONE))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> place(ctx, BlockPosArgument.getBlockPos(ctx, "pos"), Rotation.NONE))
                                        .then(Commands.argument("rotation", TemplateRotationArgument.templateRotation())
                                                .executes(ctx -> place(ctx, BlockPosArgument.getBlockPos(ctx, "pos"),
                                                        TemplateRotationArgument.getRotation(ctx, "rotation")))))))
                .then(Commands.literal("locate")
                        .then(Commands.argument("id", ResourceLocationArgument.id()).suggests(DEFINITIONS)
                                .executes(this::locate)))
                .then(Commands.literal("load")
                        .then(Commands.argument("template", ResourceLocationArgument.id())
                                .executes(ctx -> load(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> load(ctx, BlockPosArgument.getBlockPos(ctx, "pos"))))))
                .then(Commands.literal("save")
                        .then(Commands.argument("template", ResourceLocationArgument.id())
                                .then(Commands.argument("from", BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                                                .executes(ctx -> save(ctx, 48, false))
                                                .then(Commands.argument("pieceSize", IntegerArgumentType.integer(1, 256))
                                                        .executes(ctx -> save(ctx, IntegerArgumentType.getInteger(ctx, "pieceSize"), false))
                                                        .then(Commands.argument("includeEntities", BoolArgumentType.bool())
                                                                .executes(ctx -> save(ctx, IntegerArgumentType.getInteger(ctx, "pieceSize"),
                                                                        BoolArgumentType.getBool(ctx, "includeEntities")))))))));
    }

    private int list(CommandContext<CommandSourceStack> ctx) {
        var src = ctx.getSource();
        if (BigStructureRegistry.all().isEmpty()) {
            baseCommand.sendInfoMess(src, "No big structures registered");
            return 0;
        }
        BigStructureRegistry.all().forEach((id, def) -> {
            var manifest = ManifestLoader.get(src.getServer(), def.template());
            var size = manifest.map(m -> m.size().getX() + "x" + m.size().getY() + "x" + m.size().getZ()).orElse("missing manifest!");
            baseCommand.sendInfoMess(src, id + " (" + size + (def.worldgen().isPresent() ? ", worldgen" : "") + ")");
        });
        return BigStructureRegistry.all().size();
    }

    private int place(CommandContext<CommandSourceStack> ctx, BlockPos pos, Rotation rotation) throws CommandSyntaxException {
        var src = ctx.getSource();
        var id = ResourceLocationArgument.getId(ctx, "id");
        var def = BigStructureRegistry.get(id);
        if (def == null) {
            baseCommand.sendErrorMess(src, "Unknown big structure " + id);
            return 0;
        }
        return startPlacement(src, id, def, pos, rotation, BigStructurePlacer.Mode.PLACE);
    }

    private int load(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        var template = ResourceLocationArgument.getId(ctx, "template");
        return startPlacement(ctx.getSource(), template, BigStructureDefinition.commandOnly(template), pos, Rotation.NONE, BigStructurePlacer.Mode.EDIT);
    }

    private int startPlacement(CommandSourceStack src, ResourceLocation id, BigStructureDefinition def, BlockPos pos, Rotation rotation, BigStructurePlacer.Mode mode) {
        ManifestLoader.invalidate(def.template());
        var manifest = ManifestLoader.get(src.getServer(), def.template());
        if (manifest.isEmpty()) {
            baseCommand.sendErrorMess(src, "Manifest of " + def.template() + " not found (see log)");
            return 0;
        }
        var instance = new StructureInstance(id, def, manifest.get(), pos, rotation);
        var job = new PlacementJob(src.getLevel(), instance, mode, msg -> src.sendSystemMessage(msg));
        BigStructureJobs.submit(job);
        BoundingBox box = instance.boundingBox();
        baseCommand.sendRunningMess(src, "Placing " + id + " (" + job.chunkCount() + " chunks) from "
                + box.minX() + " " + box.minY() + " " + box.minZ() + " to " + box.maxX() + " " + box.maxY() + " " + box.maxZ());
        return 1;
    }

    private int locate(CommandContext<CommandSourceStack> ctx) {
        var src = ctx.getSource();
        var id = ResourceLocationArgument.getId(ctx, "id");
        var def = BigStructureRegistry.get(id);
        if (def == null || def.worldgen().isEmpty()) {
            baseCommand.sendErrorMess(src, "Big structure " + id + " does not generate naturally");
            return 0;
        }
        var from = BlockPos.containing(src.getPosition());
        var found = BigStructureLocator.locateNearest(src.getLevel(), id, from, 32);
        if (found.isEmpty()) {
            baseCommand.sendErrorMess(src, "Could not find " + id + " nearby");
            return 0;
        }
        var center = found.get().center();
        var box = found.get().boundingBox();
        int dist = (int) Math.sqrt(center.distSqr(from));
        var tp = "/tp @s " + center.getX() + " " + (box.maxY() + 5) + " " + center.getZ();
        src.sendSystemMessage(Component.literal(" §a§l✔ §7" + id + " at ")
                .append(Component.literal("[" + center.getX() + ", " + box.minY() + ", " + center.getZ() + "]")
                        .withStyle(s -> s.withColor(ChatFormatting.GREEN)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to teleport")))))
                .append(Component.literal(" §7(" + dist + " blocks away, rotation " + found.get().rotation() + ")")));
        return dist;
    }

    private int save(CommandContext<CommandSourceStack> ctx, int pieceSize, boolean entities) throws CommandSyntaxException {
        var src = ctx.getSource();
        var template = ResourceLocationArgument.getId(ctx, "template");
        var box = BoundingBox.fromCorners(BlockPosArgument.getBlockPos(ctx, "from"), BlockPosArgument.getBlockPos(ctx, "to"));
        var size = new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan());
        var job = new ExportJob(src.getLevel(), template, new BlockPos(box.minX(), box.minY(), box.minZ()), size,
                new Vec3i(pieceSize, pieceSize, pieceSize), entities, msg -> src.sendSystemMessage(msg));
        BigStructureJobs.submit(job);
        baseCommand.sendRunningMess(src, "Saving " + template + " (" + size.getX() + "x" + size.getY() + "x" + size.getZ()
                + ", " + job.pieceCount() + " pieces)");
        return 1;
    }
}
