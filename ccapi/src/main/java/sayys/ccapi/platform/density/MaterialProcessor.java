package sayys.ccapi.platform.density;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.density.CompileContext;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.generation.PrimerProcessor;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.material.MaterialContext;
import sayys.ccapi.api.material.MaterialRule;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.material.MaterialSetup;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.core.biome.BiomeManager;
import sayys.ccapi.core.biome.QuartCache;
import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Applies the rules registered with {@link MaterialRules} to the base stone of new chunks, block by block, the first
 * rule that answers deciding, as modern vanilla's material rules decide its underground.
 */
public final class MaterialProcessor implements PrimerProcessor {
    public static final MaterialProcessor INSTANCE = new MaterialProcessor();

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final Map<World, MaterialRule.Evaluator[]> compiled = new WeakHashMap<>();
    private final ThreadLocal<SamplerContext> contexts = new ThreadLocal<>();

    private MaterialProcessor() {}

    /**
     * Tests whether a world has material rules to apply.
     *
     * @param world the world
     * @return {@code true} if it does
     */
    public boolean appliesTo(World world) {
        return this.evaluators(world).length > 0;
    }

    private MaterialRule.Evaluator[] evaluators(World world) {
        synchronized (this.compiled) {
            return this.compiled.computeIfAbsent(world, MaterialProcessor::compile);
        }
    }

    private static MaterialRule.Evaluator[] compile(World world) {
        List<MaterialRule.Evaluator> evaluators = new ArrayList<>();
        List<String> names = new ArrayList<>();
        UndergroundPolicy policy = null;
        MaterialSetup setup = null;

        for (MaterialRules.Entry entry : MaterialRules.registered()) {
            if (!entry.dimensions().contains(world)) {
                continue;
            }

            if (policy == null) {
                policy = CCAPI.getPolicy(world);
                setup = new MaterialSetup(
                    world.getSeed(),
                    world,
                    new CompileContext(world.getSeed(), world),
                    WorldGenerationContext.of(world)
                );
            }

            if (policy.get(PolicyKeys.materialEnabled(entry.id()))) {
                evaluators.add(entry.rule().compile(setup));
                names.add(entry.id().toString());
            }
        }

        if (!names.isEmpty()) {
            LOGGER.info("Material rules of dimension {}: {}", world.provider.getDimension(), names);
        }

        return evaluators.toArray(MaterialRule.Evaluator[]::new);
    }

    @Override
    public void process(PrimerContext context, ChunkPrimer primer) {
        World world = context.world();
        MaterialRule.Evaluator[] evaluators = this.evaluators(world);

        if (evaluators.length == 0) {
            return;
        }

        PrimerTerrain terrain = new PrimerTerrain(context, primer);
        SamplerContext sampling = this.contexts.get();

        if (sampling == null) {
            sampling = SamplerContext.forChunks(CCAPI.getUnderground(world).seaLevel());
            this.contexts.set(sampling);
        }

        sampling.begin(terrain);
        ChunkBiomeGetter biomes = new ChunkBiomeGetter(context, terrain);
        MaterialContext material = new MaterialContext(sampling, biomes::get);
        int minY = context.height().minY();
        int maxY = context.height().maxY();
        int worldX = SectionPos.sectionToBlockCoord(context.chunkX());
        int worldZ = SectionPos.sectionToBlockCoord(context.chunkZ());
        MaterialPlacements placements = MaterialPlacements.start(world, context.chunkX(), context.chunkZ(), minY, maxY);

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                for (int y = minY; y <= maxY; y++) {
                    IBlockState current = primer.getBlockState(x, y, z);

                    if (!BaseStone.test(current)) {
                        continue;
                    }

                    material.setBlock(current);

                    for (MaterialRule.Evaluator evaluator : evaluators) {
                        IBlockState state = evaluator.apply(material, worldX + x, y, worldZ + z);

                        if (state != null) {
                            primer.setBlockState(x, y, z, state);
                            placements.mark(x, y, z);
                            break;
                        }
                    }
                }
            }
        }
    }

    /**
     * The biome at a block of the chunk: the 3D biome its quarts will be filled with in dimensions that have them,
     * resolved once the first rule asks, the column's biome otherwise.
     */
    private static final class ChunkBiomeGetter {
        private final PrimerContext context;
        private final PrimerTerrain terrain;
        private @Nullable QuartCache quarts;
        private @Nullable BiomeManager biomes;
        private boolean resolved;

        ChunkBiomeGetter(PrimerContext context, PrimerTerrain terrain) {
            this.context = context;
            this.terrain = terrain;
        }

        Biome get(int x, int y, int z) {
            if (!this.resolved) {
                this.resolved = true;
                World world = this.context.world();

                if (WorldBiomes.isEnabled(world)) {
                    this.quarts = new QuartCache(
                        WorldBiomes.source(world).createResolverForChunk(this.terrain),
                        this.context.chunkX(),
                        this.context.chunkZ(),
                        this.context.height().minY(),
                        this.context.height().maxY()
                    );
                    this.biomes = new BiomeManager(this.quarts, WorldBiomes.zoomSeed(world));
                }
            }

            if (this.quarts == null || this.biomes == null) {
                return this.context.biomes()[ChunkColumns.ofBlock(x, z)];
            }

            Biome common = this.quarts.commonBiome(x, y, z);

            return common != null ? common : this.biomes.getBiome(x, y, z);
        }
    }
}
