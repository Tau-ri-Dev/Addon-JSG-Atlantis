package dev.tauri.jsgatlantis.bigstructure.locate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.tauri.jsgatlantis.bigstructure.BigStructureLocator;
import dev.tauri.jsgatlantis.bigstructure.BigStructureRegistry;
import dev.tauri.jsgatlantis.bigstructure.BigStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Vanilla structure that marks where a big structure is, so vanilla features work with big structures:
 * {@code /locate structure}, explorer maps, "inside structure" checks, structure spawn overrides.
 * <p>
 * It places no blocks (the big structure itself is placed by {@link dev.tauri.jsgatlantis.bigstructure.BigStructureFeature}).
 * It only creates a structure start, with one empty piece covering the big structure's bounding box, in the chunk where
 * the big structure is centered.
 * <p>
 * Usage: {@code data/<ns>/worldgen/structure/<name>.json} with {@code "type": "jsg_atlantis:big_structure"} and
 * {@code "big_structure": "<definition id>"}, plus a structure set using {@code minecraft:random_spread} with the
 * <b>same spacing, separation and salt</b> as the definition's worldgen settings (checked at server start).
 */
public class BigStructureMarker extends Structure {
    public static final Codec<BigStructureMarker> CODEC = RecordCodecBuilder.create(i -> i.group(
            settingsCodec(i),
            ResourceLocation.CODEC.fieldOf("big_structure").forGetter(BigStructureMarker::bigStructure)
    ).apply(i, BigStructureMarker::new));

    private final ResourceLocation bigStructure;

    public BigStructureMarker(StructureSettings settings, ResourceLocation bigStructure) {
        super(settings);
        this.bigStructure = bigStructure;
    }

    public ResourceLocation bigStructure() {
        return bigStructure;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var def = BigStructureRegistry.get(bigStructure);
        if (def == null || def.worldgen().isEmpty()) return Optional.empty();
        var level = findLevel(context.chunkGenerator());
        if (level == null) return Optional.empty();

        var wg = def.worldgen().get();
        var chunk = context.chunkPos();
        var instance = BigStructureLocator.instanceInRegion(level, bigStructure, def,
                Math.floorDiv(chunk.x, wg.spacing()), Math.floorDiv(chunk.z, wg.spacing()));
        if (instance.isEmpty()) return Optional.empty();
        var center = instance.get().center();
        if (!new ChunkPos(center).equals(chunk)) return Optional.empty();

        var box = instance.get().boundingBox();
        return Optional.of(new GenerationStub(new BlockPos(center.getX(), box.minY(), center.getZ()),
                builder -> builder.addPiece(new Piece(box))));
    }

    /**
     * Structure generation context has no level, find the one using this generator.
     */
    @Nullable
    private static ServerLevel findLevel(ChunkGenerator generator) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        for (var level : server.getAllLevels())
            if (level.getChunkSource().getGenerator() == generator) return level;
        return null;
    }

    @Override
    public StructureType<?> type() {
        return BigStructures.MARKER_TYPE.get();
    }

    /**
     * Empty piece; only defines the structure's bounding box.
     */
    public static class Piece extends StructurePiece {
        public Piece(BoundingBox box) {
            super(BigStructures.MARKER_PIECE.get(), 0, box);
        }

        public Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(BigStructures.MARKER_PIECE.get(), tag);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        }
    }
}
