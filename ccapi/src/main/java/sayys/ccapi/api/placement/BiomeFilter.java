package sayys.ccapi.api.placement;

import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

/**
 * Keeps a position whose biome belongs to the registered feature's {@link FeatureScope}, as modern vanilla's
 * {@code BiomeFilter}. In dimensions with 3D biomes, the biome of the block counts.
 */
public final class BiomeFilter implements PlacementFilter {
    private static final BiomeFilter INSTANCE = new BiomeFilter();

    private BiomeFilter() {}

    /** Returns the filter. */
    public static BiomeFilter biome() {
        return INSTANCE;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException outside a registered feature
     */
    @Override
    public boolean shouldPlace(PlacementContext context, Random random, BlockPos origin) {
        Predicate<Biome> biomes = context.biomes();

        if (biomes == null) {
            throw new IllegalStateException("Tried to biome check a feature placed outside a registration");
        }

        return biomes.test(context.world().getBiome(origin));
    }

    @Override
    public String toString() {
        return "BiomeFilter";
    }
}
