package sayys.ccapi.platform.biome;

import java.util.function.Function;

import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraftforge.common.DimensionManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.Biomes3D;
import sayys.ccapi.api.biome.LegacyBiomeSource;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.biome.BiomeManager;
import sayys.ccapi.core.biome.CaveBiomeSource;
import sayys.ccapi.platform.config.CCAPIConfig;
import sayys.ccapi.platform.height.ServerHeights;

/**
 * Entry point to the 3D biome state of worlds.
 */
public final class WorldBiomes {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final int OVERWORLD = 0;

    private WorldBiomes() {}

    /**
     * Tests whether a world uses 3D biomes.
     *
     * @param world the world
     * @return {@code true} if enabled
     */
    public static boolean isEnabled(@Nullable World world) {
        return world instanceof BiomeState state && state.ccapi$biomes3d();
    }

    /**
     * Returns the seed of a world's per-block biome zoom.
     *
     * @param world the world
     * @return the hashed world seed, 0 without 3D biomes
     */
    public static long zoomSeed(@Nullable World world) {
        return world instanceof BiomeState state ? state.ccapi$biomeZoomSeed() : 0L;
    }

    /**
     * Tests whether the configuration or a mod asks for 3D biomes in a dimension.
     *
     * @param dimensionId the dimension id
     * @return {@code true} if requested
     */
    public static boolean isRequested(int dimensionId) {
        for (int configured : CCAPIConfig.BIOMES.dimensions) {
            if (configured == dimensionId) {
                return true;
            }
        }

        return Biomes3D.registeredDimensions().contains(dimensionId)
            || CCAPIConfig.DEBUG.depthTestBiomes && dimensionId == OVERWORLD;
    }

    /** Warns about configured 3D biome dimensions that no dimension is registered for, which would stay unused. */
    public static void warnUnknownDimensions() {
        for (int configured : CCAPIConfig.BIOMES.dimensions) {
            if (!DimensionManager.isDimensionRegistered(configured)) {
                LOGGER.warn("3D biomes are configured for dimension {}, which is not registered", configured);
            }
        }
    }

    /**
     * Resolves the 3D biome state of a server world while it is constructed: enabled if requested or if the
     * world has used 3D biomes for the dimension before, which the world save records.
     *
     * @param world the world
     * @param saveHandler its save handler
     * @param dimensionId its dimension id
     */
    public static void attachServer(World world, ISaveHandler saveHandler, int dimensionId) {
        if (world instanceof BiomeState state) {
            boolean enabled = ServerHeights.resolveBiomes(saveHandler, dimensionId, isRequested(dimensionId));

            state.ccapi$setBiomes3d(enabled, BiomeManager.obfuscateSeed(world.getSeed()));
        }
    }

    /**
     * Returns the biome source of a server world, created on first use: the registered source, else a
     * {@link LegacyBiomeSource} over the world's biome provider.
     *
     * @param world the world
     * @return the source
     * @throws IllegalStateException if the world carries no 3D biome state
     */
    public static BiomeSource source(World world) {
        if (!(world instanceof BiomeState state)) {
            throw new IllegalStateException("World " + world + " carries no 3D biome state");
        }

        BiomeSource source = state.ccapi$biomeSource();

        if (source == null) {
            int dimensionId = world.provider.getDimension();
            Function<World, BiomeSource> factory = Biomes3D.registeredSource(dimensionId);
            source = factory != null ? factory.apply(world) : new LegacyBiomeSource(world.getBiomeProvider());

            if (CCAPIConfig.DEBUG.depthTestBiomes && dimensionId == OVERWORLD) {
                source = new DepthTestBiomeSource(source);
            }

            source = CaveBiomeLayer.wrap(world, source);
            source = OverlaidBiomeSource.wrap(world, source);

            state.ccapi$setBiomeSource(source);
        }

        return source;
    }

    /**
     * Returns the layer that places a dimension's cave biomes, under the overlays other mods put over it. Overlays
     * replace the biomes of a few quarts, such as river channels, so the layer still says where each cave biome goes.
     *
     * @param world the world
     * @return the layer, or {@code null} if the world has no 3D biomes or no cave biomes
     */
    public static @Nullable CaveBiomeSource caveBiomes(World world) {
        if (!isEnabled(world)) {
            return null;
        }

        BiomeSource source = source(world);

        if (source instanceof OverlaidBiomeSource overlaid) {
            source = overlaid.wrapped();
        }

        return source instanceof CaveBiomeSource layer ? layer : null;
    }

    /**
     * Returns the biome at the surface of a column. In worlds with 3D biomes: the 2D biome a loaded chunk stores,
     * which is the biome at the column's topmost block, or, while the chunk is still being generated, the biome
     * of the dimension's 2D biome provider, which the generator builds the surface from. Never loads a chunk.
     * Without 3D biomes: the column's 2D biome, as {@code World#getBiome} returns it.
     *
     * @param world the world
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the biome
     */
    public static Biome getSurfaceBiome(World world, int x, int z) {
        BlockPos pos = new BlockPos(x, 0, z);

        if (!isEnabled(world)) {
            return world.getBiome(pos);
        }

        Chunk chunk = BiomeLookup.loaded(world)
            .get(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));

        return chunk != null
            ? ColumnBiomes.get(chunk, SectionPos.sectionRelative(x), SectionPos.sectionRelative(z))
            : world.getBiomeProvider().getBiome(pos, Biomes.PLAINS);
    }

    /**
     * Returns the biome of a quart: in worlds with 3D biomes the stored quart of a loaded chunk, else on a
     * server the biome source; otherwise the column's 2D biome.
     *
     * @param world the world
     * @param quartX the quart X coordinate
     * @param quartY the quart Y coordinate
     * @param quartZ the quart Z coordinate
     * @return the biome
     */
    public static Biome getNoiseBiome(World world, int quartX, int quartY, int quartZ) {
        if (isEnabled(world)) {
            Chunk chunk = BiomeLookup.loaded(world).get(QuartPos.toSection(quartX), QuartPos.toSection(quartZ));
            Biome stored = chunk == null ? null : ChunkBiomes.getNoiseBiome(chunk, quartX, quartY, quartZ);

            if (stored != null) {
                return stored;
            }

            if (!world.isRemote) {
                return source(world).createResolver().getNoiseBiome(quartX, quartY, quartZ);
            }
        }

        return world.getBiome(new BlockPos(QuartPos.toBlock(quartX), 0, QuartPos.toBlock(quartZ)));
    }
}
