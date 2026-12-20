package sayys.ccapi.api.density;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of density functions that carve the underground of new chunks, as modern vanilla's noise caves, for any
 * chunk generator and at any height.
 *
 * <p>Caves &amp; Cliffs API ships no cave shapes. Per chunk, all carving functions of the dimension are combined by
 * {@code min}, then all supporting functions by {@code max}; blocks with a negative result are carved, before 1.12.2's
 * cave and ravine carvers run.</p>
 *
 * <pre>{@code
 * UndergroundDensity.carve(new ResourceLocation("examplemod", "cheese"), Dimensions.of(0), cheese);
 * UndergroundDensity.support(new ResourceLocation("examplemod", "pillars"), Dimensions.of(0), pillars);
 * UndergroundDensity.aquifer(new ResourceLocation("examplemod", "aquifer"), Dimensions.of(0), aquifer);
 * }</pre>
 *
 * <p>Each registration gets the policy switch {@code underground_density/<namespace>/<path>/enabled};
 * {@link PolicyKeys#UNDERGROUND_DENSITY_ENABLED} switches all of a dimension's.</p>
 */
public final class UndergroundDensity {
    private UndergroundDensity() {}

    /**
     * Registers a function that carves where it is negative.
     *
     * @param id the id, naming its policy switch
     * @param dimensions the dimensions it carves in
     * @throws IllegalStateException if a server has already started loading
     * @throws IllegalArgumentException if the id is taken
     */
    public static void carve(ResourceLocation id, Dimensions dimensions, DensityFunction function) {
        Registries.UNDERGROUND_DENSITY.register(id, Kind.CARVE, dimensions, function);
    }

    /**
     * Registers a function that keeps rock where it is positive, against every carving function, as modern
     * vanilla's pillars.
     *
     * @param id the id, naming its policy switch
     * @param dimensions the dimensions it applies in
     * @throws IllegalStateException if a server has already started loading
     * @throws IllegalArgumentException if the id is taken
     */
    public static void support(ResourceLocation id, Dimensions dimensions, DensityFunction function) {
        Registries.UNDERGROUND_DENSITY.register(id, Kind.SUPPORT, dimensions, function);
    }

    /**
     * Registers the aquifer of some dimensions, which fills carved space below their fluid levels. Of several for one
     * dimension, the last applies. Without one, carved space is air, with the cave fluid below the lava level.
     * {@link PolicyKeys#UNDERGROUND_DENSITY_AQUIFERS} switches it per dimension.
     *
     * @param id the id, unique among registered aquifers
     * @param dimensions the dimensions it applies in
     * @param config its inputs
     * @throws IllegalStateException if a server has already started loading
     * @throws IllegalArgumentException if the id is taken
     */
    public static void aquifer(ResourceLocation id, Dimensions dimensions, AquiferConfig config) {
        Registries.UNDERGROUND_DENSITY.aquifer(new Aquifer(id, dimensions, config));
    }

    /**
     * Returns the aquifer of a world.
     *
     * @return the inputs of the last aquifer registered for it, or {@code null} for none
     */
    public static @Nullable AquiferConfig aquifer(World world) {
        return Registries.UNDERGROUND_DENSITY.aquifer(world);
    }

    /**
     * Returns the registrations applying in a world.
     *
     * @return the registrations, in order of registration
     */
    public static List<Entry> registered(World world) {
        return Registries.UNDERGROUND_DENSITY.registered(world);
    }

    /** Returns every registered function, in order of registration. */
    public static List<Entry> registered() {
        return Registries.UNDERGROUND_DENSITY.registered();
    }

    /** Returns every registered aquifer, in order of registration. */
    public static List<Aquifer> aquifers() {
        return Registries.UNDERGROUND_DENSITY.aquifers();
    }

    /** How a function combines with the others. */
    public enum Kind {
        /** Carves where negative; combined by {@code min}. */
        CARVE,
        /** Keeps rock where positive; combined by {@code max} with the carving result. */
        SUPPORT
    }

    /**
     * A registration.
     *
     * @param kind how it combines
     * @param dimensions the dimensions it applies in
     * @param key its policy switch
     */
    public record Entry(
        ResourceLocation id,
        Kind kind,
        Dimensions dimensions,
        DensityFunction function,
        PolicyKey<Boolean> key
    ) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(function, "function");
            Objects.requireNonNull(key, "key");
        }

        /** Returns the mod that registered the function: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * A registered aquifer.
     *
     * @param dimensions the dimensions it applies in
     * @param config its inputs
     */
    public record Aquifer(ResourceLocation id, Dimensions dimensions, AquiferConfig config) {
        public Aquifer {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(config, "config");
        }

        /** Returns the mod that registered the aquifer: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }
}
