package sayys.ccapi.api.biome;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of {@link BiomeOverlay}s, applied in registration order.
 *
 * <p>Register overlays during mod loading, at the latest in post-initialization. Each can be switched off in the policy
 * ({@link PolicyKeys#biomeOverlayEnabled}).</p>
 *
 * <pre>{@code
 * BiomeOverlays.register(new ResourceLocation("examplemod", "rivers"), Dimensions.of(0), new RiverBiomeOverlay());
 * }</pre>
 */
public final class BiomeOverlays {
    private BiomeOverlays() {}

    /**
     * A registered overlay.
     *
     * @param id the id, also used in the policy
     * @param dimensions the dimensions it applies in
     * @param key the policy key that switches it
     */
    public record Entry(ResourceLocation id, Dimensions dimensions, BiomeOverlay overlay, PolicyKey<Boolean> key) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(overlay, "overlay");
            Objects.requireNonNull(key, "key");
        }

        /** Returns the mod that registered the overlay: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers an overlay, and the policy key that switches it.
     *
     * @param id the id, unique among registered overlays
     * @param dimensions the dimensions it applies in
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, Dimensions dimensions, BiomeOverlay overlay) {
        Registries.BIOME_OVERLAYS.register(id, dimensions, overlay);
    }

    /** Returns the registered overlays, in registration order. */
    public static List<Entry> registered() {
        return Registries.BIOME_OVERLAYS.registered();
    }
}
