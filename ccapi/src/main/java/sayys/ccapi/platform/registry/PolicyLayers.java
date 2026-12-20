package sayys.ccapi.platform.registry;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.policy.Policies;

/**
 * The layers mods write policy values to, behind {@link Policies}: the global one, one per world type and one per
 * dimension. A layer is created on first use by the factory its caller passes, since only {@link Policies} can
 * create one, and takes values until the registry closes.
 */
public final class PolicyLayers extends Registry {
    private final Map<String, Policies.Layer> worldTypes = new ConcurrentHashMap<>();
    private final Map<Integer, Policies.Layer> dimensions = new ConcurrentHashMap<>();
    private volatile Policies.@Nullable Layer global;

    /** Creates an empty, open registry. */
    public PolicyLayers() {
        super("Policies have to be registered before a server loads its worlds");
    }

    /**
     * Refuses a value once the registry is closed; called by a layer before it takes one.
     *
     * @throws IllegalStateException if the registry is closed
     */
    public void checkWritable() {
        checkOpen();
    }

    /**
     * Returns the global layer.
     *
     * @param factory creates the layer on first use
     * @return the layer
     */
    public synchronized Policies.Layer global(Function<PolicyLayers, Policies.Layer> factory) {
        Policies.Layer layer = this.global;

        if (layer == null) {
            layer = factory.apply(this);
            this.global = layer;
        }

        return layer;
    }

    /**
     * Returns the layer of a world type.
     *
     * @param name the world type's name, in any case
     * @param factory creates the layer on first use
     * @return the layer
     */
    public Policies.Layer worldType(String name, Function<PolicyLayers, Policies.Layer> factory) {
        return this.worldTypes.computeIfAbsent(
            Objects.requireNonNull(name, "name").toLowerCase(Locale.ROOT),
            ignored -> factory.apply(this)
        );
    }

    /**
     * Returns the layer of a dimension.
     *
     * @param dimensionId the dimension
     * @param factory creates the layer on first use
     * @return the layer
     */
    public Policies.Layer dimension(int dimensionId, Function<PolicyLayers, Policies.Layer> factory) {
        return this.dimensions.computeIfAbsent(dimensionId, ignored -> factory.apply(this));
    }

    /**
     * Returns the layer of a world type, if one was written to.
     *
     * @param name the world type's name, in any case
     * @return the layer, or {@code null}
     */
    public Policies.@Nullable Layer existingWorldType(String name) {
        return this.worldTypes.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Returns the layer of a dimension, if one was written to.
     *
     * @param dimensionId the dimension
     * @return the layer, or {@code null}
     */
    public Policies.@Nullable Layer existingDimension(int dimensionId) {
        return this.dimensions.get(dimensionId);
    }

    /**
     * Returns the layers of world types.
     *
     * @return the layers by lowercase name
     */
    public Map<String, Policies.Layer> worldTypes() {
        return Collections.unmodifiableMap(this.worldTypes);
    }

    /**
     * Returns the layers of dimensions.
     *
     * @return the layers by dimension id
     */
    public Map<Integer, Policies.Layer> dimensions() {
        return Collections.unmodifiableMap(this.dimensions);
    }
}
