package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of the features that generate in new chunks.
 *
 * <p>Register features during mod loading, at the latest in post-initialization. They generate step by step, in
 * registration order within a step. Each has its own random per chunk, so adding or removing a feature never moves
 * others.</p>
 *
 * <p>Positions start at {@code (chunkX * 16 + 8, bottom, chunkZ * 16 + 8)}; add {@link InSquarePlacement} to spread
 * them over the area 1.12.2 populates. Features registered with {@link FeatureReach#REGION} start at the chunk's own
 * corner and may change the 3x3 chunks around it, as modern vanilla's.</p>
 *
 * <p>The policy can switch each feature off ({@link PolicyKeys#placement}) and change the numbers of its
 * {@link CountPlacement}, {@link RarityFilter} and {@link HeightRangePlacement} ({@link PolicyKeys#placementCount},
 * {@link PolicyKeys#placementRarity}, {@link PolicyKeys#placementMinY}, {@link PolicyKeys#placementMaxY}).</p>
 *
 * <pre>{@code
 * PlacedFeatures.register(new ResourceLocation("examplemod", "ore_tin"), GenerationStep.UNDERGROUND_ORES,
 *     PlacedFeature.of(OreFeature.hosted(tinOre, 9), CountPlacement.of(16), InSquarePlacement.spread(),
 *         HeightRangePlacement.triangle(VerticalAnchor.absolute(-16), VerticalAnchor.absolute(112)),
 *         BiomeFilter.biome()),
 *     FeatureScope.dimensions(0));
 * }</pre>
 */
public final class PlacedFeatures {
    private PlacedFeatures() {}

    /**
     * A registered feature.
     *
     * @param id the id, also used in the configuration to disable the feature
     * @param scope the dimensions and biomes
     * @param reach when and over which chunks it generates
     */
    public record Entry(
        ResourceLocation id,
        GenerationStep step,
        PlacedFeature feature,
        FeatureScope scope,
        FeatureReach reach
    ) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(step, "step");
            Objects.requireNonNull(feature, "feature");
            Objects.requireNonNull(scope, "scope");
            Objects.requireNonNull(reach, "reach");
        }

        /** Returns the mod that registered it: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a feature that generates in 1.12.2's population.
     *
     * @param id the id, unique among registered features
     * @param scope the dimensions and biomes
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, GenerationStep step, PlacedFeature feature, FeatureScope scope) {
        register(id, step, feature, scope, FeatureReach.POPULATION);
    }

    /**
     * Registers a feature.
     *
     * @param id the id, unique among registered features
     * @param scope the dimensions and biomes
     * @param reach when and over which chunks it generates
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(
        ResourceLocation id,
        GenerationStep step,
        PlacedFeature feature,
        FeatureScope scope,
        FeatureReach reach
    ) {
        Registries.PLACED_FEATURES.register(new Entry(id, step, feature, scope, reach));
    }

    /** Returns the registered features by step, in the order of registration within a step. */
    public static List<Entry> registered() {
        return Registries.PLACED_FEATURES.registered();
    }
}
