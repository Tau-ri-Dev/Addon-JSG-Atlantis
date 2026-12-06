package dev.tauri.jsgatlantis.bigstructure.jigsaw;

import dev.tauri.jsgcore.mapping.JSGMapping;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.tauri.jsgatlantis.bigstructure.OccupancyCache;
import dev.tauri.jsgatlantis.bigstructure.StructureInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.Pools;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Grows vanilla template pools from the jigsaw blocks of a big structure.
 * <p>
 * The algorithm follows vanilla {@code JigsawPlacement.Placer} but starts from the big structure's jigsaw blocks
 * (listed in its manifest) instead of a single start piece. Everything it uses is deterministic (seeded random,
 * noise-based heights, the structure's templates), so every chunk computes exactly the same pieces. The result is
 * cached per instance.
 * <p>
 * Collision is checked against the whole big structure, not its piece files: grown pieces may fill empty space
 * of the structure (courtyards, ...) and cross piece seams freely, but never overlap its built blocks or each other.
 */
public final class BigStructureJigsawExpander {
    private static final Logger LOGGER = LoggerFactory.getLogger("BigStructures");
    /**
     * Ground level delta of the big structure itself (same as the vanilla default for pool elements).
     */
    private static final int ROOT_GROUND_LEVEL_DELTA = 1;

    private static final Cache<Key, List<PoolElementStructurePiece>> CACHE = CacheBuilder.newBuilder()
            .maximumSize(256)
            .expireAfterAccess(10, TimeUnit.MINUTES)
            .build();

    private static final Object EXPAND_LOCK = new Object();

    private record Key(ResourceKey<Level> dimension, long seed, ResourceLocation id, BlockPos origin, Rotation rotation) {
    }

    private BigStructureJigsawExpander() {
    }

    public static void clear() {
        CACHE.invalidateAll();
    }

    public static List<PoolElementStructurePiece> getPieces(ServerLevel level, StructureInstance instance) {
        var key = new Key(level.dimension(), level.getSeed(), instance.id(), instance.origin(), instance.rotation());
        try {
            return CACHE.get(key, () -> {
                // one expansion at a time: vanilla's StructureTemplate.Palette caches filterBlocks lookups in a plain
                // HashMap, so expanding with the same pool templates on several threads at once corrupts it
                // (ConcurrentModificationException). Expansions are cheap and cached per instance.
                synchronized (EXPAND_LOCK) {
                    return expand(level, instance);
                }
            });
        } catch (ExecutionException e) {
            LOGGER.error("Failed to expand jigsaws of big structure {}", instance.id(), e.getCause());
            return List.of();
        }
    }

    private static List<PoolElementStructurePiece> expand(ServerLevel level, StructureInstance instance) {
        var manifest = instance.manifest();
        if (manifest.jigsaws().isEmpty() || instance.definition().jigsawMaxDepth() <= 0) return List.of();

        var templates = level.getStructureManager();
        var structureBox = instance.boundingBox();
        var global = new FreeSpace(instance.jigsawBox(), box -> collidesWithStructure(templates, instance, structureBox, box));
        var random = RandomSource.create(level.getSeed() ^ Mth.getSeed(instance.origin()) ^ instance.id().hashCode());
        var placer = new Placer(level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL),
                instance.definition().jigsawMaxDepth(), level.getChunkSource().getGenerator(),
                level.getChunkSource().randomState(), level, templates, random);

        var rootJigsaws = new it.unimi.dsi.fastutil.objects.ObjectArrayList<StructureTemplate.StructureBlockInfo>();
        for (var jigsaw : manifest.jigsaws())
            rootJigsaws.add(new StructureTemplate.StructureBlockInfo(instance.toWorld(jigsaw.pos()), jigsaw.state(instance.rotation()), jigsaw.toNbt()));
        net.minecraft.Util.shuffle(rootJigsaws, random);

        placer.tryPlacingChildren(rootJigsaws, structureBox, true, ROOT_GROUND_LEVEL_DELTA, global, null, 0);
        while (!placer.placing.isEmpty()) {
            var state = placer.placing.removeFirst();
            var piece = state.piece;
            var jigsaws = piece.getElement().getShuffledJigsawBlocks(templates, piece.getPosition(), piece.getRotation(), random);
            placer.tryPlacingChildren(jigsaws, piece.getBoundingBox(),
                    piece.getElement().getProjection() == StructureTemplatePool.Projection.RIGID,
                    piece.getGroundLevelDelta(), state.free, piece, state.depth);
        }
        LOGGER.debug("Big structure {} at {}: {} jigsaw pieces", instance.id(), instance.origin(), placer.pieces.size());
        return List.copyOf(placer.pieces);
    }

    private static boolean collidesWithStructure(StructureTemplateManager templates, StructureInstance instance,
                                                 BoundingBox structureBox, BoundingBox box) {
        if (!structureBox.intersects(box)) return false;
        int minX = Math.max(box.minX(), structureBox.minX()), maxX = Math.min(box.maxX(), structureBox.maxX());
        int minY = Math.max(box.minY(), structureBox.minY()), maxY = Math.min(box.maxY(), structureBox.maxY());
        int minZ = Math.max(box.minZ(), structureBox.minZ()), maxZ = Math.min(box.maxZ(), structureBox.maxZ());
        var pos = new BlockPos.MutableBlockPos();
        for (int y = minY; y <= maxY; y++)
            for (int x = minX; x <= maxX; x++)
                for (int z = minZ; z <= maxZ; z++)
                    if (OccupancyCache.isOccupied(templates, instance, instance.toLocal(pos.set(x, y, z))))
                        return true;
        return false;
    }

    private record PieceState(PoolElementStructurePiece piece, FreeSpace free, int depth) {
    }

    private static final class Placer {
        private final Registry<StructureTemplatePool> pools;
        private final int maxDepth;
        private final ChunkGenerator generator;
        private final RandomState randomState;
        private final ServerLevel heightAccessor;
        private final StructureTemplateManager templates;
        private final RandomSource random;
        final List<PoolElementStructurePiece> pieces = new ArrayList<>();
        final Deque<PieceState> placing = new ArrayDeque<>();

        Placer(Registry<StructureTemplatePool> pools, int maxDepth, ChunkGenerator generator, RandomState randomState,
               ServerLevel heightAccessor, StructureTemplateManager templates, RandomSource random) {
            this.pools = pools;
            this.maxDepth = maxDepth;
            this.generator = generator;
            this.randomState = randomState;
            this.heightAccessor = heightAccessor;
            this.templates = templates;
            this.random = random;
        }

        /**
         * Port of vanilla {@code JigsawPlacement.Placer#tryPlacingChildren} that works for any parent (a pool piece
         * or the big structure itself, when {@code parentPiece} is null).
         */
        void tryPlacingChildren(List<StructureTemplate.StructureBlockInfo> parentJigsaws, BoundingBox parentBox,
                                boolean parentRigid, int parentGroundDelta, FreeSpace outerFree,
                                @Nullable PoolElementStructurePiece parentPiece, int depth) {
            int parentMinY = parentBox.minY();
            FreeSpace innerFree = null;

            jigsaws:
            for (var jigsaw : parentJigsaws) {
                var facing = JigsawBlock.getFrontFacing(jigsaw.state());
                var jigsawPos = jigsaw.pos();
                var attachPos = jigsawPos.relative(facing);
                int jigsawRelY = jigsawPos.getY() - parentMinY;
                int surfaceY = -1;

                var poolKey = ResourceKey.create(Registries.TEMPLATE_POOL, JSGMapping.rl(jigsaw.nbt().getString("pool")));
                Optional<? extends Holder<StructureTemplatePool>> poolHolder = pools.getHolder(poolKey);
                if (poolHolder.isEmpty()) {
                    LOGGER.warn("Big structure jigsaw: empty or non-existent pool {}", poolKey.location());
                    continue;
                }
                var pool = poolHolder.get();
                if (pool.value().size() == 0 && !pool.is(Pools.EMPTY)) {
                    LOGGER.warn("Big structure jigsaw: empty or non-existent pool {}", poolKey.location());
                    continue;
                }
                var fallback = pool.value().getFallback();
                if (fallback.value().size() == 0 && !fallback.is(Pools.EMPTY)) {
                    LOGGER.warn("Big structure jigsaw: empty or non-existent fallback pool of {}", poolKey.location());
                    continue;
                }

                FreeSpace free;
                if (parentPiece != null && parentBox.isInside(attachPos)) {
                    if (innerFree == null) innerFree = new FreeSpace(parentBox, null);
                    free = innerFree;
                } else {
                    free = outerFree;
                }

                List<StructurePoolElement> candidates = new ArrayList<>();
                if (depth != maxDepth) candidates.addAll(pool.value().getShuffledTemplates(random));
                candidates.addAll(fallback.value().getShuffledTemplates(random));

                for (var element : candidates) {
                    if (element == EmptyPoolElement.INSTANCE) break;

                    for (var rotation : Rotation.getShuffled(random)) {
                        var childJigsaws = element.getShuffledJigsawBlocks(templates, BlockPos.ZERO, rotation, random);
                        for (var childJigsaw : childJigsaws) {
                            if (!JigsawBlock.canAttach(jigsaw, childJigsaw)) continue;

                            var childJigsawPos = childJigsaw.pos();
                            var childOrigin = attachPos.subtract(childJigsawPos);
                            var childBoxRaw = element.getBoundingBox(templates, childOrigin, rotation);
                            int childMinY = childBoxRaw.minY();
                            boolean childRigid = element.getProjection() == StructureTemplatePool.Projection.RIGID;
                            int childJigsawY = childJigsawPos.getY();
                            int relY = jigsawRelY - childJigsawY + facing.getStepY();
                            int targetMinY;
                            if (parentRigid && childRigid) {
                                targetMinY = parentMinY + relY;
                            } else {
                                if (surfaceY == -1)
                                    surfaceY = generator.getFirstFreeHeight(jigsawPos.getX(), jigsawPos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, heightAccessor, randomState);
                                targetMinY = surfaceY - childJigsawY;
                            }
                            int dy = targetMinY - childMinY;
                            var childBox = childBoxRaw.moved(0, dy, 0);
                            if (!free.fits(childBox)) continue;

                            free.occupy(childBox);
                            int groundDelta = childRigid ? parentGroundDelta - relY : element.getGroundLevelDelta();
                            var piece = new PoolElementStructurePiece(templates, element, childOrigin.offset(0, dy, 0), groundDelta, rotation, childBox);
                            pieces.add(piece);
                            if (depth + 1 <= maxDepth)
                                placing.addLast(new PieceState(piece, free, depth + 1));
                            continue jigsaws;
                        }
                    }
                }
            }
        }
    }
}
