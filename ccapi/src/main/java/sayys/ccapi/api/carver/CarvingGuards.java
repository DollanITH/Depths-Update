package sayys.ccapi.api.carver;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of {@link CarvingGuard}s.
 *
 * <p>Register guards during mod loading, at the latest in post-initialization. Each can be switched off in the policy
 * ({@link PolicyKeys#carvingGuardEnabled}).</p>
 *
 * <pre>{@code
 * CarvingGuards.register(new ResourceLocation("examplemod", "river"), Dimensions.of(0), (world, chunkX, chunkZ, marks) -> {
 *     // mark the water this mod's river will place in the chunk
 *     marks.mark(x, z, bottomY, levelY);
 * });
 * }</pre>
 */
public final class CarvingGuards {
    private CarvingGuards() {}

    /**
     * A registered guard.
     *
     * @param id the id, also used in the policy
     * @param dimensions the dimensions it is asked in
     * @param key the policy key that switches it
     */
    public record Entry(ResourceLocation id, Dimensions dimensions, CarvingGuard guard, PolicyKey<Boolean> key) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(guard, "guard");
            Objects.requireNonNull(key, "key");
        }

        /** Returns the mod that registered the guard: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a guard, and the policy key that switches it.
     *
     * @param id the id, unique among registered guards
     * @param dimensions the dimensions it is asked in
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, Dimensions dimensions, CarvingGuard guard) {
        Registries.CARVING_GUARDS.register(id, dimensions, guard);
    }

    /** Returns the registered guards, in registration order. */
    public static List<Entry> registered() {
        return Registries.CARVING_GUARDS.registered();
    }
}
