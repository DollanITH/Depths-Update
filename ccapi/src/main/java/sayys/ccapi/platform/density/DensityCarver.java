package sayys.ccapi.platform.density;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.density.AquiferConfig;
import sayys.ccapi.api.density.CompileContext;
import sayys.ccapi.api.density.DensityFunction;
import sayys.ccapi.api.density.DensityFunctions;
import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.density.UndergroundDensity;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.generation.PrimerProcessor;
import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.core.ChunkColumns;

/**
 * Carves the underground density registered for a world into its new chunks: per block of a carvable material,
 * samples the combined density and replaces the block with air, or below the lava level with the cave fluid, where it
 * is negative.
 *
 * <p>Keeps the rules 1.12.2's carvers keep: no carving next to or shortly under water, carving allowed by height
 * only, the surface block pulled down onto exposed filler; and plugs columns left without ground, which 1.12.2's
 * decorators cannot handle.</p>
 */
public final class DensityCarver implements PrimerProcessor {
    public static final DensityCarver INSTANCE = new DensityCarver();

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final Map<World, State> states = new WeakHashMap<>();
    private final ThreadLocal<SamplerContext> contexts = new ThreadLocal<>();

    private DensityCarver() {}

    /**
     * Tests whether a world has underground density to carve.
     *
     * @param world the world
     * @return {@code true} if it does
     */
    public boolean appliesTo(World world) {
        return this.state(world).sampler() != null;
    }

    /**
     * Returns the combined density of a world, for diagnostics.
     *
     * @param world the world
     * @return the sampler, or {@code null} without density to carve
     */
    public @Nullable DensitySampler sampler(World world) {
        return this.state(world).sampler();
    }

    private State state(World world) {
        synchronized (this.states) {
            return this.states.computeIfAbsent(world, DensityCarver::compile);
        }
    }

    private static State compile(World world) {
        List<UndergroundDensity.Entry> entries = UndergroundDensity.registered(world);
        AquiferConfig aquifer = UndergroundDensity.aquifer(world);

        if (entries.isEmpty() && aquifer == null) {
            return State.NONE;
        }

        UndergroundPolicy policy = CCAPI.getPolicy(world);
        int dimensionId = world.provider.getDimension();

        if (!policy.get(PolicyKeys.UNDERGROUND_DENSITY_ENABLED)) {
            LOGGER.info("Underground density of dimension {} is switched off", dimensionId);

            return State.NONE;
        }

        DensityFunction carve = null;
        DensityFunction support = null;
        List<String> names = new ArrayList<>();

        for (UndergroundDensity.Entry entry : entries) {
            if (!policy.get(entry.key())) {
                continue;
            }

            names.add(entry.id() + (entry.kind() == UndergroundDensity.Kind.SUPPORT ? " (support)" : ""));

            if (entry.kind() == UndergroundDensity.Kind.CARVE) {
                carve = carve == null ? entry.function() : DensityFunctions.min(carve, entry.function());
            } else {
                support = support == null ? entry.function() : DensityFunctions.max(support, entry.function());
            }
        }

        CompileContext compile = new CompileContext(world.getSeed(), world);
        DensitySampler sampler = null;

        if (carve == null) {
            LOGGER.info("Underground density of dimension {}: nothing to carve", dimensionId);
        } else {
            LOGGER.info("Underground density of dimension {}: {}", dimensionId, names);
            sampler = (support == null ? carve : DensityFunctions.max(carve, support)).compile(compile);
        }

        if (aquifer == null || !policy.get(PolicyKeys.UNDERGROUND_DENSITY_AQUIFERS)) {
            return sampler == null ? State.NONE : new State(sampler, null, Integer.MIN_VALUE, null, false);
        }

        NoiseAquifer.Samplers samplers = new NoiseAquifer.Samplers(
            compile.compileChunkIndependent(aquifer.barrier()),
            compile.compileChunkIndependent(aquifer.fluidLevelFloodedness()),
            compile.compileChunkIndependent(aquifer.fluidLevelSpread()),
            compile.compileChunkIndependent(aquifer.lava()),
            aquifer.exclusion() == null ? null : compile.compileChunkIndependent(aquifer.exclusion()),
            compile.compileChunkIndependent(aquifer.surfaceLevel())
        );
        // Seeded as modern vanilla seeds its aquifer.
        PositionalRandomFactory random = RandomSource.xoroshiro(world.getSeed())
            .forkPositional()
            .fromHashOf("minecraft:aquifer")
            .forkPositional();
        boolean carvers = policy.get(PolicyKeys.UNDERGROUND_DENSITY_CARVER_AQUIFERS);
        int maxY = aquifer.maxY().resolveY(compile.generation());
        LOGGER.info(
            "Aquifer of dimension {} up to y = {}{}",
            dimensionId,
            maxY,
            carvers ? ", also for 1.12.2's carvers" : ""
        );

        return new State(sampler, samplers, maxY, random, carvers);
    }

    /**
     * Tests whether 1.12.2's carvers use the aquifer of a world.
     *
     * @param world the world
     * @return {@code true} if they do
     */
    public boolean usesCarverAquifer(World world) {
        State state = this.state(world);

        return state.aquifer() != null && state.carverAquifers();
    }

    /**
     * Returns the carving of a chunk for 1.12.2's carvers: the one the density carver started, or a new one in
     * worlds whose aquifer the carvers use.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param primer the chunk's blocks, before the carver changes them
     * @return the carving, or {@code null} where the aquifer does not apply to the carvers
     */
    public @Nullable ChunkCarving carvingForCarvers(World world, int chunkX, int chunkZ, ChunkPrimer primer) {
        ChunkCarving current = ChunkCarving.current(world, chunkX, chunkZ);

        if (current != null) {
            return current.usedByCarvers() ? current : null;
        }

        State state = this.state(world);

        if (state.aquifer() == null || !state.carverAquifers()) {
            return null;
        }

        HeightInfo height = CCAPI.getHeightInfo(world);
        ChunkCarving carving = this.startCarving(
            world,
            chunkX,
            chunkZ,
            primer,
            height,
            state,
            SamplerContext.unbounded()
        );

        return carving.usedByCarvers() ? carving : null;
    }

    /**
     * Returns the carving of a chunk for carvers of modern vanilla's kind, which use the aquifer wherever a world has
     * one: the carving already started, or a new one.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param primer the chunk's blocks, before the carvers change them
     * @return the carving, or {@code null} in worlds without an aquifer
     */
    @Nullable
    ChunkCarving carvingForModernCarvers(World world, int chunkX, int chunkZ, ChunkPrimer primer) {
        ChunkCarving current = ChunkCarving.current(world, chunkX, chunkZ);

        if (current != null) {
            return current;
        }

        State state = this.state(world);

        if (state.aquifer() == null) {
            return null;
        }

        return this.startCarving(
            world,
            chunkX,
            chunkZ,
            primer,
            CCAPI.getHeightInfo(world),
            state,
            SamplerContext.unbounded()
        );
    }

    private ChunkCarving startCarving(
        World world,
        int chunkX,
        int chunkZ,
        ChunkPrimer primer,
        HeightInfo height,
        State state,
        SamplerContext sampling
    ) {
        UndergroundSettings underground = CCAPI.getUnderground(world);
        int minY = height.minY();
        int aquiferMaxY = Math.min(state.aquiferMaxY(), height.maxY());
        int worldX = SectionPos.sectionToBlockCoord(chunkX);
        int worldZ = SectionPos.sectionToBlockCoord(chunkZ);
        NoiseAquifer aquifer = state.aquifer() == null || aquiferMaxY < minY
            ? null
            : new NoiseAquifer(
                state.aquifer(),
                sampling,
                state.aquiferRandom(),
                underground,
                worldX,
                minY,
                worldZ,
                worldX + SectionPos.SECTION_MAX_INDEX,
                aquiferMaxY,
                worldZ + SectionPos.SECTION_MAX_INDEX
            );
        // Read before carving: the fluid placed by one carver must not stop another. Guards add the fluid other mods
        // place after the carvers.
        WaterColumns water = WaterColumns.scan(world, chunkX, chunkZ, primer, minY, height.maxY());
        ChunkCarving carving = new ChunkCarving(
            world,
            chunkX,
            chunkZ,
            water,
            aquifer,
            underground.lavaLevel(),
            aquiferMaxY,
            state.carverAquifers()
        );
        ChunkCarving.start(carving);

        return carving;
    }

    @Override
    public void process(PrimerContext context, ChunkPrimer primer) {
        State carving = this.state(context.world());
        DensitySampler sampler = carving.sampler();

        if (sampler == null) {
            return;
        }

        PrimerTerrain terrain = new PrimerTerrain(context, primer);
        UndergroundSettings underground = CCAPI.getUnderground(context.world());
        SamplerContext sampling = this.contexts.get();

        if (sampling == null) {
            sampling = SamplerContext.forChunks(underground.seaLevel());
            this.contexts.set(sampling);
        }

        sampling.begin(terrain);

        int minY = context.height().minY();
        int maxY = context.height().maxY();
        int worldX = SectionPos.sectionToBlockCoord(context.chunkX());
        int worldZ = SectionPos.sectionToBlockCoord(context.chunkZ());
        int lavaLevel = underground.lavaLevel();
        IBlockState air = Blocks.AIR.getDefaultState();
        IBlockState lava = Blocks.LAVA.getDefaultState();
        ChunkCarving shared = ChunkCarving.current(context.world(), context.chunkX(), context.chunkZ());

        if (shared == null) {
            shared = this.startCarving(
                context.world(),
                context.chunkX(),
                context.chunkZ(),
                primer,
                context.height(),
                carving,
                sampling
            );
        }

        WaterColumns water = shared.water();
        NoiseAquifer aquifer = shared.aquifer();
        int aquiferMaxY = shared.aquiferMaxY();

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                Biome biome = context.biomes()[ChunkColumns.index(x, z)];
                IBlockState topBlock = biome == null ? null : biome.topBlock;
                IBlockState fillerBlock = biome == null ? null : biome.fillerBlock;
                int top = Math.min(terrain.surfaceY(x, z) - 1, maxY);

                for (int y = minY + 1; y <= top; y++) {
                    IBlockState state = primer.getBlockState(x, y, z);
                    IBlockState above = y < maxY ? primer.getBlockState(x, y + 1, z) : air;

                    if (!isCarvable(state, above)
                        && !MaterialPlacements.contains(context.world(), context.chunkX(), context.chunkZ(), x, y, z)
                        || !underground.isCarvingAllowed(y)) {
                        continue;
                    }

                    float density = sampler.sample(sampling, worldX + x, y, worldZ + z);

                    if (density >= 0.0F || water != null && !water.isSafe(x, y, z)) {
                        continue;
                    }

                    IBlockState substance;

                    if (aquifer != null && y <= aquiferMaxY) {
                        substance = shared.decide(x, y, z, density);

                        if (substance == null) {
                            continue;
                        }
                    } else {
                        substance = y < lavaLevel ? underground.caveFluidOr(lava, y) : air;
                    }

                    primer.setBlockState(x, y, z, substance);

                    // 1.12.2's digBlock: carving the painted surface pulls the top block down onto exposed filler.
                    if (substance == air
                        && state == topBlock
                        && y > minY
                        && primer.getBlockState(x, y - 1, z) == fillerBlock) {
                        primer.setBlockState(x, y - 1, z, topBlock);
                    }
                }
            }
        }

        plugEmptyColumns(primer, terrain, minY);
    }

    /** The blocks 1.12.2's carvers cut through, with base stone in place of stone; sand and gravel not under water. */
    private static boolean isCarvable(IBlockState state, IBlockState above) {
        Block block = state.getBlock();

        if (block == Blocks.SAND || block == Blocks.GRAVEL) {
            return above.getMaterial() != Material.WATER;
        }

        return BaseStone.test(state)
            || block == Blocks.DIRT
            || block == Blocks.GRASS
            || block == Blocks.MYCELIUM
            || block == Blocks.HARDENED_CLAY
            || block == Blocks.STAINED_HARDENED_CLAY
            || block == Blocks.SANDSTONE
            || block == Blocks.RED_SANDSTONE;
    }

    /**
     * 1.12.2's decorators draw heights from the heightmap and fail on columns without ground above {@code y = 0},
     * so a column carved empty there gets two blocks of stone back.
     */
    private static void plugEmptyColumns(ChunkPrimer primer, PrimerTerrain terrain, int minY) {
        IBlockState stone = Blocks.STONE.getDefaultState();

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                int surface = terrain.surfaceY(x, z);

                if (surface <= 1) {
                    continue;
                }

                boolean ground = false;

                for (int y = surface - 1; y >= Math.max(1, minY); y--) {
                    Material material = primer.getBlockState(x, y, z).getMaterial();

                    if (material != Material.AIR && !material.isLiquid()) {
                        ground = true;
                        break;
                    }
                }

                if (!ground) {
                    primer.setBlockState(x, 1, z, stone);
                    primer.setBlockState(x, 2, z, stone);
                }
            }
        }
    }

    private record State(
        @Nullable DensitySampler sampler,
        NoiseAquifer.@Nullable Samplers aquifer,
        int aquiferMaxY,
        @Nullable PositionalRandomFactory aquiferRandom,
        boolean carverAquifers
    ) {
        static final State NONE = new State(null, null, Integer.MIN_VALUE, null, false);
    }
}
