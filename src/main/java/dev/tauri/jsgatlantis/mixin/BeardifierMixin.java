package dev.tauri.jsgatlantis.mixin;

import dev.tauri.jsgatlantis.bigstructure.BigStructureTerrain;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.Beardifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds big structures to the terrain adaptation ("beard") of a chunk. Vanilla only adapts terrain for structures
 * referenced by the chunk, and references only reach 8 chunks from a structure's start, which is not enough for big
 * structures.
 */
@Mixin(Beardifier.class)
public abstract class BeardifierMixin {
    @Inject(method = "forStructuresInChunk", at = @At("RETURN"), cancellable = true)
    private static void jsg$addBigStructures(StructureManager structureManager, ChunkPos chunkPos, CallbackInfoReturnable<Beardifier> cir) {
        var level = ((StructureManagerAccessor) structureManager).jsg$getLevel();
        var extended = BigStructureTerrain.extend(level, chunkPos, cir.getReturnValue());
        if (extended != null) cir.setReturnValue(extended);
    }
}
