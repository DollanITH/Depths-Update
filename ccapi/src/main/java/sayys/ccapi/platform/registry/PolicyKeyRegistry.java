package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.util.ResourceLocation;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyType;

/**
 * The policy keys behind {@link PolicyKeys}. Registering a key again returns the one registered, also once the
 * registry is closed.
 */
public final class PolicyKeyRegistry extends Registry {
    private final Map<ResourceLocation, PolicyKey<?>> keys = new ConcurrentHashMap<>();

    /** Creates an empty, open registry. */
    public PolicyKeyRegistry() {
        super("Policy keys have to be registered before a server loads its worlds");
    }

    /**
     * Registers a key, or returns the key registered under its id.
     *
     * @param key the key
     * @param <T> the key's value type
     * @return the registered key
     * @throws IllegalArgumentException if another key is registered under the id
     * @throws IllegalStateException if the key is new and the registry is closed
     */
    public synchronized <T> PolicyKey<T> register(PolicyKey<T> key) {
        Objects.requireNonNull(key, "key");
        PolicyKey<?> existing = this.keys.get(key.id());

        if (existing != null) {
            if (existing.type() != key.type() || existing.isRanged() != key.isRanged()) {
                throw new IllegalArgumentException("Another key is registered as " + key.id());
            }

            return cast(existing, key.type());
        }

        checkOpen();
        this.keys.put(key.id(), key);

        return key;
    }

    /**
     * Returns the key registered under an id.
     *
     * @param id the id
     * @return the key, or {@code null}
     */
    public @Nullable PolicyKey<?> get(ResourceLocation id) {
        return this.keys.get(id);
    }

    /**
     * Returns the key registered under an id, as a key of a type.
     *
     * @param id the id
     * @param type the expected type
     * @param <T> the value type
     * @return the key, or {@code null}
     * @throws IllegalArgumentException if the key has another type
     */
    public <T> @Nullable PolicyKey<T> get(ResourceLocation id, PolicyType<T> type) {
        PolicyKey<?> key = this.keys.get(id);

        return key == null ? null : cast(key, type);
    }

    /**
     * Returns the keys, sorted by id.
     *
     * @return the keys
     */
    public Collection<PolicyKey<?>> registered() {
        List<PolicyKey<?>> sorted = new ArrayList<>(this.keys.values());
        sorted.sort(Comparator.comparing(key -> key.id().toString()));

        return sorted;
    }

    @SuppressWarnings("unchecked")
    private static <T> PolicyKey<T> cast(PolicyKey<?> key, PolicyType<T> type) {
        if (key.type() != type) {
            throw new IllegalArgumentException("Key " + key + " has type " + key.type() + ", not " + type);
        }

        return (PolicyKey<T>) key;
    }
}
