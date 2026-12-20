package sayys.ccapi.api.biome;

import java.util.List;
import java.util.Optional;

import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.biome.Climate.Parameter;
import sayys.ccapi.api.biome.Climate.ParameterPoint;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Cave biomes of dimensions with classic terrain, placed below the surface by climate and depth as modern vanilla
 * places lush caves and dripstone caves.
 *
 * <p>The climate comes from {@link ClassicClimate}, the depth from the generated terrain. The nearest parameter point
 * decides, as in modern vanilla: the dimension's own biomes stand at depths {@code 0} and {@code 1}, so an underground
 * biome appears only between about 13 and 122 blocks below the surface.</p>
 *
 * <pre>{@code
 * // modern vanilla's lush caves
 * CaveBiomes.register(0, LUSH_CAVES, CaveBiomes.underground(FULL, Parameter.span(0.7F, 1.0F), FULL, FULL, FULL));
 * }</pre>
 *
 * <p>Registering enables 3D biomes for the dimension. The policy can switch off the whole layer
 * ({@link PolicyKeys#CAVE_BIOMES_ENABLED}) or one biome ({@link #key(Biome)}), and make a biome rarer
 * ({@link #offsetKey(Biome)}).</p>
 */
public final class CaveBiomes {
    /** The full range of a parameter, {@code -1} to {@code 1}. */
    public static final Parameter FULL_RANGE = Parameter.span(-1.0F, 1.0F);
    /** The depth of underground biomes in modern vanilla, about 26 to 115 blocks below the surface. */
    public static final Parameter UNDERGROUND_DEPTH = Parameter.span(0.2F, 0.9F);
    /** The depth of bottom biomes in modern vanilla, such as the deep dark, about 141 blocks below the surface. */
    public static final Parameter BOTTOM_DEPTH = Parameter.point(1.1F);

    private CaveBiomes() {}

    /**
     * Returns the parameters of an underground biome, as modern vanilla's {@code addUndergroundBiome}: the given
     * climate at depth {@code 0.2} to {@code 0.9}.
     */
    public static ParameterPoint underground(
        Parameter temperature,
        Parameter humidity,
        Parameter continentalness,
        Parameter erosion,
        Parameter weirdness
    ) {
        return Climate.parameters(temperature, humidity, continentalness, erosion, UNDERGROUND_DEPTH, weirdness, 0.0F);
    }

    /**
     * Returns the parameters of a bottom biome, as modern vanilla's {@code addBottomBiome}: the given climate at
     * depth {@code 1.1}.
     */
    public static ParameterPoint bottom(
        Parameter temperature,
        Parameter humidity,
        Parameter continentalness,
        Parameter erosion,
        Parameter weirdness
    ) {
        return Climate.parameters(temperature, humidity, continentalness, erosion, BOTTOM_DEPTH, weirdness, 0.0F);
    }

    /**
     * Registers a cave biome of a dimension and enables 3D biomes for it. A biome may be registered at several points
     * and in several dimensions. Its policy settings are {@code enabled}, {@code offset} and {@code surface_biomes} in
     * {@code cave_biomes/<namespace>/<path>}.
     *
     * @param biome the biome, registered with Forge
     * @param parameters where the biome is placed
     * @throws IllegalStateException if a server has already started loading
     * @throws IllegalArgumentException if the biome has no registry name
     */
    public static void register(int dimensionId, Biome biome, ParameterPoint parameters) {
        Registries.CAVE_BIOMES.register(dimensionId, biome, parameters);
    }

    /**
     * Registers a cave biome that generates only under some surface biomes, such as ice caves under snowy biomes, and
     * enables 3D biomes for the dimension. Elsewhere the next nearest cave biome takes its place, or the surface biome
     * continues down. The set is the default of the policy setting {@code surface_biomes}, so packs can add their own
     * biomes.
     *
     * @param biome the biome, registered with Forge
     * @param parameters where the biome is placed
     * @param surfaceBiomes the surface biomes it generates under
     * @throws IllegalStateException if a server has already started loading
     * @throws IllegalArgumentException if the biome has no registry name, or was registered with other surface biomes
     */
    @Experimental
    public static void register(int dimensionId, Biome biome, ParameterPoint parameters, BiomeSet surfaceBiomes) {
        Registries.CAVE_BIOMES.register(dimensionId, biome, parameters, Optional.of(surfaceBiomes));
    }

    /**
     * Returns the cave biomes of a dimension.
     *
     * @return the biomes at their points, in order of registration
     */
    public static List<Climate.Entry<Biome>> registered(int dimensionId) {
        return Registries.CAVE_BIOMES.registered(dimensionId);
    }

    /**
     * Returns the policy switch of a registered cave biome.
     *
     * @return the key, or {@code null} if the biome is not a registered cave biome
     */
    public static @Nullable PolicyKey<Boolean> key(Biome biome) {
        return Registries.CAVE_BIOMES.key(biome);
    }

    /**
     * Returns the policy setting that makes a registered cave biome rarer: a value from {@code 0} to {@code 1}
     * added to the offset of its parameter points.
     *
     * @return the key, or {@code null} if the biome is not a registered cave biome
     */
    public static @Nullable PolicyKey<Double> offsetKey(Biome biome) {
        return Registries.CAVE_BIOMES.offsetKey(biome);
    }

    /**
     * Returns the policy setting of the surface biomes a registered cave biome generates under; empty for any.
     *
     * @return the key, or {@code null} if the biome is not a registered cave biome
     */
    @Experimental
    public static @Nullable PolicyKey<Optional<BiomeSet>> surfaceBiomesKey(Biome biome) {
        return Registries.CAVE_BIOMES.surfaceBiomesKey(biome);
    }
}
