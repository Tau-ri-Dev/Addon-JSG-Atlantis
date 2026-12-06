package dev.tauri.jsgatlantis.bigstructure;

import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlock;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockEntity;
import dev.tauri.jsgatlantis.bigstructure.block.BigStructureBlockPacket;
import dev.tauri.jsgatlantis.bigstructure.command.BigStructureCommand;
import dev.tauri.jsgatlantis.bigstructure.jigsaw.BigStructureJigsawExpander;
import dev.tauri.jsgatlantis.bigstructure.job.BigStructureJobs;
import dev.tauri.jsgcore.common.command.JSGCommand;
import dev.tauri.jsgcore.common.packet.SimplePacketHandler;
import dev.tauri.jsgcore.common.registry.helper.DeferredRegisterWrapper;
import dev.tauri.jsgcore.common.registry.helper.RegistryHelper;
import dev.tauri.jsgcore.common.registry.helper.RegistryObjectWrapper;
import dev.tauri.jsgcore.mapping.JSGMapping;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import dev.tauri.jsgatlantis.bigstructure.locate.BigStructureMarker;
import dev.tauri.jsgatlantis.bigstructure.locate.MarkerValidator;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Entry point of the big structure system.
 * <p>
 * Big structures are structures of any size, stored as a grid of piece templates (see {@link BigStructureManifest})
 * and placed chunk by chunk, so they are not limited by vanilla structure size limits.
 *
 * <h2>Usage from an addon</h2>
 * <ol>
 *     <li>Exactly one mod calls {@link #init(String, RegistryHelper, IEventBus)} from its constructor (this addon does).
 *     It registers the Big Structure Block, the worldgen feature, the network channel, the command
 *     ({@code /jsg bigstructure}) and the reload listener.</li>
 *     <li>Any mod adds structures with a datapack file {@code data/<ns>/big_structures/<name>.json}
 *     (see {@link BigStructureDefinition}) and the pieces + manifest in {@code data/<ns>/structures/<path>/}, or calls
 *     {@link BigStructureRegistry#register} from code.</li>
 *     <li>Optionally, for vanilla {@code /locate structure} support, add a {@link BigStructureMarker} structure
 *     ({@code data/<ns>/worldgen/structure/<name>.json}, type {@code <owner>:big_structure}) and a structure set using
 *     {@code minecraft:random_spread} with the same spacing, separation and salt as the definition.</li>
 *     <li>The owning mod also needs the biome modifier, configured feature and placed feature JSONs
 *     ({@code data/<ns>/forge/biome_modifier/big_structures.json}, {@code data/<ns>/worldgen/...}) that add
 *     {@code <ns>:big_structure} to every biome.</li>
 * </ol>
 * Structures can also be placed from code: build a {@link StructureInstance} and submit a
 * {@link dev.tauri.jsgatlantis.bigstructure.job.PlacementJob} to {@link BigStructureJobs}.
 */
public final class BigStructures {
    private static String modId;
    private static SimplePacketHandler network;

    public static RegistryObjectWrapper<Block> BLOCK;
    public static RegistryObjectWrapper<BlockEntityType<BigStructureBlockEntity>> BLOCK_ENTITY;
    public static RegistryObjectWrapper<Feature<NoneFeatureConfiguration>> FEATURE;
    public static RegistryObjectWrapper<StructureType<BigStructureMarker>> MARKER_TYPE;
    public static RegistryObjectWrapper<StructurePieceType> MARKER_PIECE;

    private BigStructures() {
    }

    public static void init(String ownerModId, RegistryHelper registryHelper, IEventBus modBus) {
        if (modId != null) throw new IllegalStateException("BigStructures already initialized by " + modId);
        modId = ownerModId;

        BLOCK = registryHelper.block().register("big_structure_block", BigStructureBlock::new);
        BLOCK_ENTITY = registryHelper.be().register("big_structure_block", RegistryHelper.beSupplier(BigStructureBlockEntity::new, BLOCK));
        FEATURE = registryHelper.feature().register("big_structure", BigStructureFeature::new);
        MARKER_TYPE = registryHelper.structureType().register("big_structure", () -> () -> BigStructureMarker.CODEC);
        var pieces = DeferredRegisterWrapper.of(DeferredRegister.create(Registries.STRUCTURE_PIECE, ownerModId));
        MARKER_PIECE = pieces.register("big_structure_marker", () -> BigStructureMarker.Piece::new);
        registryHelper.toRegister(pieces);
        registryHelper.beRenderers(() -> dev.tauri.jsgatlantis.bigstructure.client.BigStructuresClient.renderers());

        new BigStructureCommand(JSGCommand.JSG_COMMAND_BASE);

        network = new SimplePacketHandler(JSGMapping.rl(modId, "big_structures"), "1");
        network.registerPacketToServer(BigStructureBlockPacket.class, BigStructureBlockPacket::new);
        modBus.addListener(EventPriority.NORMAL, false, BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.OP_BLOCKS && e.hasPermissions())
                e.accept(BLOCK.get());
        });

        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, AddReloadListenerEvent.class, e -> e.addListener(new BigStructureRegistry.ReloadListener()));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, TickEvent.ServerTickEvent.class, BigStructureJobs::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStartedEvent.class, e -> MarkerValidator.validate(e.getServer()));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppedEvent.class, e -> {
            BigStructureJobs.clear();
            clearCaches();
        });
    }

    public static String modId() {
        return modId;
    }

    public static SimplePacketHandler network() {
        return network;
    }

    /**
     * Clears all caches (manifests, locations, jigsaw expansions, occupancy). Called on datapack reload, server stop
     * and after saving a structure.
     */
    public static void clearCaches() {
        ManifestLoader.clear();
        OccupancyCache.clear();
        PieceColumnCache.clear();
        BigStructureLocator.clear();
        BigStructureJigsawExpander.clear();
    }
}
