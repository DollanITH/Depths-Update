package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.carver.Carver;
import sayys.ccapi.api.carver.Carvers;
import sayys.ccapi.api.placement.FeatureScope;
import sayys.ccapi.api.policy.PolicyKeys;

/** The carvers behind {@link Carvers}, in registration order, which their seeds follow. */
public final class CarverRegistry extends Registry {
    private final Map<ResourceLocation, Carvers.Entry> entries = new LinkedHashMap<>();
    private volatile List<Carvers.Entry> ordered = List.of();

    /** Creates an empty, open registry. */
    public CarverRegistry() {
        super("Carvers have to be registered before a server loads its worlds");
    }

    /**
     * Registers a carver, and its policy keys.
     *
     * @param id the carver's id
     * @param carver the carver
     * @param scope where it carves
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a carver of the same id is registered
     */
    public synchronized void register(ResourceLocation id, Carver carver, FeatureScope scope) {
        checkOpen();

        if (this.entries.containsKey(id)) {
            throw new IllegalArgumentException("Carver " + id + " is already registered");
        }

        this.entries.put(id, new Carvers.Entry(id, carver, scope, this.entries.size()));
        PolicyKeys.register(PolicyKeys.carverEnabled(id));
        PolicyKeys.register(PolicyKeys.carverProbability(id));
        PolicyKeys.register(PolicyKeys.carverMinY(id));
        PolicyKeys.register(PolicyKeys.carverMaxY(id));
        this.ordered = List.copyOf(new ArrayList<>(this.entries.values()));
    }

    /**
     * Returns the carvers, in registration order.
     *
     * @return the carvers
     */
    public List<Carvers.Entry> registered() {
        return this.ordered;
    }
}
