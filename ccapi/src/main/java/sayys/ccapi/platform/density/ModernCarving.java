package sayys.ccapi.platform.density;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.ChunkPrimer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.carver.Carver;
import sayys.ccapi.api.carver.Carvers;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.generation.PrimerProcessor;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.core.ChunkColumns;

/**
 * Runs the carvers registered with {@link Carvers}, as modern vanilla's chunk generator runs its carvers: every
 * chunk within 8 may start each carver its biome has, the carvers mark a mask, and the mask is filled from the top
 * of each column down through the aquifer of the chunk's carving.
 */
public final class ModernCarving implements PrimerProcessor {
    public static final ModernCarving INSTANCE = new ModernCarving();

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final int RANGE = 8;
    /** Modern vanilla spares the top blocks of the world from carving. */
    private static final int PROTECTED_TOP = 7;

    private final Map<World, List<Active>> active = new WeakHashMap<>();

    private ModernCarving() {}

    /** A registered carver as a world's policy sets it. */
    private record Active(Carvers.Entry entry, Carver carver) {}

    /**
     * Tests whether a world has carvers to run.
     *
     * @param world the world
     * @return {@code true} if it does
     */
    public boolean appliesTo(World world) {
        return !this.active(world).isEmpty();
    }

    private List<Active> active(World world) {
        synchronized (this.active) {
            return this.active.computeIfAbsent(world, ModernCarving::resolve);
        }
    }

    private static List<Active> resolve(World world) {
        List<Active> carvers = new ArrayList<>();
        UndergroundPolicy policy = null;

        for (Carvers.Entry entry : Carvers.registered()) {
            if (!entry.scope().dimensions().contains(world)) {
                continue;
            }

            if (policy == null) {
                policy = CCAPI.getPolicy(world);
            }

            if (!policy.get(PolicyKeys.carverEnabled(entry.id()))) {
                continue;
            }

            Carver carver = entry.carver();
            OptionalDouble probability = policy.get(PolicyKeys.carverProbability(entry.id()));
            OptionalInt minY = policy.get(PolicyKeys.carverMinY(entry.id()));
            OptionalInt maxY = policy.get(PolicyKeys.carverMaxY(entry.id()));

            if (probability.isPresent()) {
                carver = carver.withProbability((float) Math.max(0.0, Math.min(1.0, probability.getAsDouble())));
            }

            if (minY.isPresent() || maxY.isPresent()) {
                HeightProvider moved = carver.height()
                    .withBounds(
                        minY.isPresent() ? VerticalAnchor.absolute(minY.getAsInt()) : null,
                        maxY.isPresent() ? VerticalAnchor.absolute(maxY.getAsInt()) : null
                    );

                if (moved == null) {
                    LOGGER.warn(
                        "Carver {} has no height range the policy can move; its min_y and max_y are ignored",
                        entry.id()
                    );
                } else {
                    carver = carver.withHeight(moved);
                }
            }

            carvers.add(new Active(entry, carver));
        }

        if (!carvers.isEmpty()) {
            LOGGER.info(
                "Carvers of dimension {}: {}",
                world.provider.getDimension(),
                carvers.stream().map(a -> a.entry().id()).toList()
            );
        }

        return List.copyOf(carvers);
    }

    @Override
    public void process(PrimerContext context, ChunkPrimer primer) {
        World world = context.world();
        List<Active> carvers = this.active(world);

        if (carvers.isEmpty()) {
            return;
        }

        WorldGenerationContext generation = WorldGenerationContext.of(world);
        CarvingMask mask = new CarvingMask(context.height().minY() + 1, context.height().maxY() - PROTECTED_TOP);
        ChunkPos chunk = new ChunkPos(context.chunkX(), context.chunkZ());
        BiomeProvider biomes = world.getBiomeProvider();
        boolean anyRestricted = carvers.stream().anyMatch(a -> a.entry().scope().restrictsBiomes());
        Random random = new Random();
        long seed = world.getSeed();

        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dz = -RANGE; dz <= RANGE; dz++) {
                ChunkPos source = new ChunkPos(chunk.x + dx, chunk.z + dz);
                // The biome a start chunk has at y = 0 of its corner, as modern vanilla reads it for carvers.
                Biome biome = anyRestricted
                    ? biomes.getBiome(new BlockPos(source.getXStart(), 0, source.getZStart()))
                    : null;

                for (Active active : carvers) {
                    if (biome != null && !active.entry().scope().biomes().test(biome)) {
                        continue;
                    }

                    setLargeFeatureSeed(random, seed + active.entry().index(), source.x, source.z);

                    if (active.carver().isStartChunk(random)) {
                        active.carver().carve(generation, random, chunk, source, mask);
                    }
                }
            }
        }

        if (!mask.isEmpty()) {
            fill(context, primer, mask);
        }
    }

    /** Seeds a random for a start chunk, as modern vanilla's {@code WorldgenRandom.setLargeFeatureSeed}. */
    static void setLargeFeatureSeed(Random random, long seed, int chunkX, int chunkZ) {
        random.setSeed(seed);
        long xFactor = random.nextLong();
        long zFactor = random.nextLong();
        random.setSeed(chunkX * xFactor ^ chunkZ * zFactor ^ seed);
    }

    /** Fills the marked blocks from the top of each column down, as modern vanilla's {@code applyCarvingMask}. */
    private static void fill(PrimerContext context, ChunkPrimer primer, CarvingMask mask) {
        World world = context.world();
        UndergroundSettings underground = CCAPI.getUnderground(world);
        ChunkCarving carving = DensityCarver.INSTANCE.carvingForModernCarvers(
            world,
            context.chunkX(),
            context.chunkZ(),
            primer
        );
        boolean aquifer = carving != null && carving.aquifer() != null;
        int aquiferMaxY = aquifer ? carving.aquiferMaxY() : Integer.MIN_VALUE;
        // The water of the chunk before any carving: 1.12.2's seas, rivers and lakes are not the aquifer's, so carvers
        // keep clear of them as the noise caves do, or the aquifer would drain them.
        WaterColumns water = carving != null
            ? carving.water()
            : WaterColumns.scan(
                world,
                context.chunkX(),
                context.chunkZ(),
                primer,
                context.height().minY(),
                context.height().maxY()
            );
        int lavaLevel = underground.lavaLevel();
        IBlockState air = Blocks.AIR.getDefaultState();
        IBlockState lava = Blocks.LAVA.getDefaultState();

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                Biome biome = context.biomes()[ChunkColumns.index(x, z)];
                boolean hasGrass = false;

                for (int y = mask.maxY(); y >= mask.minY(); y--) {
                    if (!mask.isCarved(x, y, z)) {
                        continue;
                    }

                    IBlockState state = primer.getBlockState(x, y, z);

                    if (state.getBlock() == Blocks.BEDROCK
                        || !underground.isCarvingAllowed(y)
                        || state.getMaterial().isLiquid()
                        || water != null && !water.isSafe(x, y, z)) {
                        continue;
                    }

                    if (state.getBlock() == Blocks.GRASS || state.getBlock() == Blocks.MYCELIUM) {
                        hasGrass = true;
                    }

                    IBlockState substance;

                    if (aquifer && y <= aquiferMaxY) {
                        substance = carving.decide(x, y, z, 0.0);

                        if (substance == null) {
                            continue;
                        }
                    } else {
                        substance = y < lavaLevel ? underground.caveFluidOr(lava, y) : air;
                    }

                    primer.setBlockState(x, y, z, substance);

                    // Carving under the painted surface pulls its top block down onto exposed dirt.
                    if (hasGrass
                        && substance == air
                        && biome != null
                        && y - 1 >= mask.minY()
                        && primer.getBlockState(x, y - 1, z).getBlock() == Blocks.DIRT) {
                        primer.setBlockState(x, y - 1, z, biome.topBlock);
                    }
                }
            }
        }
    }
}
