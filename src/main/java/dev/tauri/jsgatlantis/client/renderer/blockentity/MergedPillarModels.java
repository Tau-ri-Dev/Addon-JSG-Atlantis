package dev.tauri.jsgatlantis.client.renderer.blockentity;

import dev.tauri.jsgatlantis.client.ClientConstants;
import dev.tauri.jsgatlantis.common.block.LightPillarBlock;
import dev.tauri.jsgatlantis.common.block.SegmentsLightPillarBlock.LightSegment;
import dev.tauri.jsgatlantis.common.blockentity.LightPillarBE;
import dev.tauri.jsgcore.client.IModelsHolder;
import dev.tauri.jsgcore.client.LoadersHolder;
import dev.tauri.jsgcore.client.loader.model.OBJModel;
import dev.tauri.jsgcore.common.entity.BiomeOverlayInstance;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Light strips of all four sides of a pillar combined into one model per texture, so the pillar needs 2 draw calls for
 * the lights instead of one for every strip.
 * <p>
 * Which strips are lit depends on the patterns of the sides, so a model is created the first time a combination
 * of patterns is rendered, and then reused by all pillars with the same combination.
 */
@ApiStatus.Internal
public final class MergedPillarModels {
    public static final String LIT_TEXTURE = "block/circular_light_pillar/lights_on";
    public static final String UNLIT_TEXTURE = "block/circular_light_pillar/lights_off";

    /**
     * Models can not be unloaded, so only this many combinations are merged.
     * Pillars with other combinations are drawn strip by strip.
     */
    public static final int MAX_COMBINATIONS = 256;

    /**
     * @param litStrips   all strips which are lit up, null if there are none
     * @param unlitStrips all strips which are not lit up, null if there are none
     */
    public record Merged(@Nullable IModelsHolder litStrips, @Nullable IModelsHolder unlitStrips) {
    }

    /**
     * Everything the merged model depends on.
     */
    public record Combination(LightPillarBlock block, int northPattern, int eastPattern, int southPattern, int westPattern, boolean powered) {
    }

    private static final Map<Combination, Merged> MERGED_MODELS = new HashMap<>();
    private static int createdModels = 0;

    /**
     * @return the merged strips of the pillar, or null if there are too many combinations already
     */
    @Nullable
    public static Merged get(LightPillarBlock block, List<List<LightSegment>> stripsBySides, LightPillarBE pillar, boolean powered) {
        var combination = powered
                ? new Combination(block,
                pillar.getSidePattern(Direction.NORTH), pillar.getSidePattern(Direction.EAST),
                pillar.getSidePattern(Direction.SOUTH), pillar.getSidePattern(Direction.WEST), true)
                // an unpowered pillar has all strips unlit, whatever the patterns are
                : new Combination(block, 0, 0, 0, 0, false);

        var merged = MERGED_MODELS.get(combination);
        if (merged == null) {
            if (MERGED_MODELS.size() >= MAX_COMBINATIONS) return null;
            merged = merge(stripsBySides, pillar, powered);
            MERGED_MODELS.put(combination, merged);
        }
        return merged;
    }

    private static Merged merge(List<List<LightSegment>> stripsBySides, LightPillarBE pillar, boolean powered) {
        var lit = new MeshBuilder();
        var unlit = new MeshBuilder();
        for (var i = 0; i < LightPillarRenderer.SIDES.length; i++) {
            var pattern = pillar.getSidePattern(LightPillarRenderer.SIDES[i]);
            var sideRotation = LightPillarRenderer.SIDE_ROTATIONS[i];
            for (var strip : stripsBySides.get(i)) {
                var isLit = strip.litUpPredicate().test(pattern, powered);
                var model = strip.modelSupplier().apply(isLit);
                var mesh = (OBJModel) ClientConstants.LOADERS_HOLDER.model().getModel(model.getModelLocation());
                (isLit ? lit : unlit).add(mesh, sideRotation);
            }
        }
        return new Merged(lit.build(LIT_TEXTURE), unlit.build(UNLIT_TEXTURE));
    }

    /**
     * Collects meshes, turns them to their side of the pillar and joins them into a single model.
     */
    private static final class MeshBuilder {
        private final List<float[]> positions = new ArrayList<>();
        private final List<float[]> normals = new ArrayList<>();
        private final List<float[]> textureCoords = new ArrayList<>();
        private int positionCount = 0;

        private void add(OBJModel mesh, Quaternionf rotation) {
            var rotatedPositions = new float[mesh.vertices.length];
            var rotatedNormals = new float[mesh.normals.length];
            var rotated = new Vector3f();
            for (var i = 0; i + 2 < rotatedPositions.length; i += 3) {
                rotation.transform(mesh.vertices[i], mesh.vertices[i + 1], mesh.vertices[i + 2], rotated);
                rotatedPositions[i] = rotated.x;
                rotatedPositions[i + 1] = rotated.y;
                rotatedPositions[i + 2] = rotated.z;

                rotation.transform(mesh.normals[i], mesh.normals[i + 1], mesh.normals[i + 2], rotated);
                rotatedNormals[i] = rotated.x;
                rotatedNormals[i + 1] = rotated.y;
                rotatedNormals[i + 2] = rotated.z;
            }
            positions.add(rotatedPositions);
            normals.add(rotatedNormals);
            textureCoords.add(mesh.textureCoords);
            positionCount += rotatedPositions.length;
        }

        /**
         * @return the joined model drawn with the texture, null if no mesh was added
         */
        @Nullable
        private IModelsHolder build(String texturePath) {
            if (positionCount == 0) return null;
            var vertexCount = positionCount / 3;
            var indices = new int[vertexCount];
            for (var i = 0; i < vertexCount; i++) indices[i] = i;

            var models = ClientConstants.LOADERS_HOLDER.model();
            var location = models.getModelResource("merged_pillar/" + (createdModels++) + ".obj");
            models.putModel(location, new OBJModel(join(positions, positionCount), join(textureCoords, vertexCount * 2), join(normals, positionCount), indices));
            return new MergedModel(location, texturePath);
        }

        private static float[] join(List<float[]> parts, int totalLength) {
            var joined = new float[totalLength];
            var offset = 0;
            for (var part : parts) {
                System.arraycopy(part, 0, joined, offset, part.length);
                offset += part.length;
            }
            return joined;
        }
    }

    /**
     * A model created at runtime which is drawn with one texture.
     */
    public static final class MergedModel implements IModelsHolder {
        public final ResourceLocation model;
        private final Map<BiomeOverlayInstance, ResourceLocation> textures = new HashMap<>();
        private final List<BiomeOverlayInstance> reportedMissingTextures = new ArrayList<>();

        private MergedModel(ResourceLocation model, String texturePath) {
            this.model = model;
            loadEntry(texturePath, false);
        }

        @Override
        public @NotNull LoadersHolder getLoadersHolder() {
            return ClientConstants.LOADERS_HOLDER;
        }

        @Override
        public @NotNull ResourceLocation getModelLocation() {
            return model;
        }

        @Override
        public @NotNull Map<BiomeOverlayInstance, ResourceLocation> getBiomeTextureResourceMap() {
            return textures;
        }

        @Override
        public @NotNull List<BiomeOverlayInstance> getNonExistingTexturesReported() {
            return reportedMissingTextures;
        }
    }
}
