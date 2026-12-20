package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.biome.BiomeSet;

/**
 * Where a registered feature generates: the dimensions it runs in, and the biomes {@link BiomeFilter} accepts.
 *
 * <pre>{@code
 * FeatureScope.dimensions(0).inBiomeTypes(BiomeDictionary.Type.MOUNTAIN)
 * }</pre>
 *
 * @param dimensions the dimensions it generates in
 * @param biomes tests the biome at a placement position, for {@link BiomeFilter}
 */
public record FeatureScope(Dimensions dimensions, Predicate<Biome> biomes) {
    /** The biome test of scopes that accept every biome. */
    public static final Predicate<Biome> ALL_BIOMES = biome -> true;

    public FeatureScope {
        Objects.requireNonNull(dimensions, "dimensions");
        Objects.requireNonNull(biomes, "biomes");
    }

    /** Returns a scope of dimensions, accepting every biome. */
    public static FeatureScope dimensions(int... dimensionIds) {
        return dimensions(Dimensions.of(dimensionIds));
    }

    /** Returns a scope of dimensions, accepting every biome. */
    public static FeatureScope dimensions(Dimensions dimensions) {
        return new FeatureScope(dimensions, ALL_BIOMES);
    }

    /**
     * Returns this scope limited to the biomes a test accepts.
     *
     * @param biomes tests the biome at a placement position
     */
    public FeatureScope withBiomes(Predicate<Biome> biomes) {
        return new FeatureScope(this.dimensions, biomes);
    }

    /** Returns this scope limited to the given biomes. */
    public FeatureScope inBiomes(Biome... biomes) {
        return this.withBiomes(BiomeSet.of(biomes));
    }

    /** Returns this scope limited to biomes with at least one of the given Forge biome dictionary types. */
    public FeatureScope inBiomeTypes(BiomeDictionary.Type... types) {
        return this.withBiomes(BiomeSet.ofTypes(types));
    }

    /**
     * Tests whether this scope limits the biomes a feature generates in. A limited feature runs in a chunk only if
     * one of its biomes occurs around it, as modern vanilla runs only the features of the biomes there.
     *
     * @return {@code false} for scopes accepting every biome through {@link #ALL_BIOMES}
     */
    public boolean restrictsBiomes() {
        return this.biomes != ALL_BIOMES;
    }

    /**
     * Describes the scope for players, such as {@code "dimension 0"}, {@code "dimension 0, biomes #MESA"} for a
     * {@link BiomeSet}, or {@code "dimension 0, some biomes"} for a biome test that cannot be printed.
     *
     * @return the description
     */
    @Override
    public String toString() {
        if (this.biomes instanceof BiomeSet set) {
            return this.dimensions + ", biomes " + set;
        }

        return this.restrictsBiomes() ? this.dimensions + ", some biomes" : this.dimensions.toString();
    }
}
