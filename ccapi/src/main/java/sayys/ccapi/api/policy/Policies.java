package sayys.ccapi.api.policy;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import sayys.ccapi.platform.registry.PolicyLayers;
import sayys.ccapi.platform.registry.Registries;

/**
 * Sets policy values in code: a mod's defaults for every world, a world type or a dimension. Every configuration file
 * overrides them.
 *
 * <p>Register during mod loading, at the latest in post-initialization.</p>
 *
 * <pre>{@code
 * Policies.dimension(0)
 *     .set(PolicyKeys.feature(VanillaFeature.RAVINES), false)
 *     .set(PolicyKeys.CAVE_FLUID, -64, -40, Optional.of(new BlockSpec("minecraft:water", BlockSpec.NO_META)));
 * }</pre>
 */
public final class Policies {
    private Policies() {}

    /**
     * The code registrations of one layer.
     */
    public static final class Layer {
        private final PolicyLayers owner;
        private final PolicyValues values = new PolicyValues();
        private final Map<ResourceLocation, String> origins = new ConcurrentHashMap<>();

        private Layer(PolicyLayers owner) {
            this.owner = owner;
        }

        /**
         * Sets the value of a key for the whole height.
         *
         * @param <T> the value type
         * @return this layer
         * @throws IllegalStateException if a server has already started loading
         */
        public <T> Layer set(PolicyKey<T> key, T value) {
            this.owner.checkWritable();
            this.values.set(PolicyKeys.register(key), value);
            this.origins.put(key.id(), activeModId());

            return this;
        }

        /**
         * Sets the value of a ranged key for a height range.
         *
         * @param key the ranged key
         * @param fromY the lowest Y, inclusive
         * @param toY the highest Y, inclusive
         * @param <T> the value type
         * @return this layer
         * @throws IllegalArgumentException if the key does not take height ranges
         * @throws IllegalStateException if a server has already started loading
         */
        public <T> Layer set(PolicyKey<T> key, int fromY, int toY, T value) {
            this.owner.checkWritable();
            this.values.setRange(PolicyKeys.register(key), fromY, toY, value);
            this.origins.put(key.id(), activeModId());

            return this;
        }

        /** Returns a copy of the values set so far. */
        public PolicyValues values() {
            return this.values.copy();
        }

        /**
         * Returns the mod that set a key in this layer, the last one if several did.
         *
         * @return the mod's id, or empty if no mod set the key here
         */
        public Optional<String> origin(PolicyKey<?> key) {
            return Optional.ofNullable(this.origins.get(key.id()));
        }
    }

    /** The mod whose loading event is running, which registrations are made by. */
    private static String activeModId() {
        ModContainer mod = Loader.instance().activeModContainer();

        return mod == null ? "unknown" : mod.getModId();
    }

    /** Returns the global layer. */
    public static Layer global() {
        return Registries.POLICIES.global(Layer::new);
    }

    /**
     * Returns the layer of a world type.
     *
     * @param name the world type's name, {@code WorldType#getName()}, in any case
     */
    public static Layer worldType(String name) {
        return Registries.POLICIES.worldType(name, Layer::new);
    }

    /** Returns the layer of a dimension. */
    public static Layer dimension(int dimensionId) {
        return Registries.POLICIES.dimension(dimensionId, Layer::new);
    }

    /**
     * Returns the code values of a world type, without creating its layer.
     *
     * @param name the world type's name
     * @return the values, empty if nothing was registered
     */
    public static PolicyValues worldTypeValues(String name) {
        Layer layer = Registries.POLICIES.existingWorldType(name);

        return layer == null ? new PolicyValues() : layer.values();
    }

    /**
     * Returns the code values of a dimension, without creating its layer.
     *
     * @return the values, empty if nothing was registered
     */
    public static PolicyValues dimensionValues(int dimensionId) {
        Layer layer = Registries.POLICIES.existingDimension(dimensionId);

        return layer == null ? new PolicyValues() : layer.values();
    }

    /**
     * Returns the layers of world types something was registered for.
     *
     * @return the layers by lower-case world type name
     */
    public static Map<String, Layer> worldTypes() {
        return Registries.POLICIES.worldTypes();
    }

    /**
     * Returns the layers of dimensions something was registered for.
     *
     * @return the layers by dimension id
     */
    public static Map<Integer, Layer> dimensions() {
        return Registries.POLICIES.dimensions();
    }
}
