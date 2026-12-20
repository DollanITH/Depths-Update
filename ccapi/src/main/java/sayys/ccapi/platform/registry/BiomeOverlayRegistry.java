package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.biome.BiomeOverlay;
import sayys.ccapi.api.biome.BiomeOverlays;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;

/** The biome overlays behind {@link BiomeOverlays}, applied in registration order. */
public final class BiomeOverlayRegistry extends Registry {
    private final List<BiomeOverlays.Entry> entries = new ArrayList<>();
    private volatile List<BiomeOverlays.Entry> registered = List.of();

    /** Creates an empty, open registry. */
    public BiomeOverlayRegistry() {
        super("Biome overlays have to be registered before a server loads its worlds");
    }

    /**
     * Registers an overlay, and the policy key that switches it.
     *
     * @param id its id
     * @param dimensions the dimensions it applies in
     * @param overlay the overlay
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if an overlay of the same id is registered
     */
    public synchronized void register(ResourceLocation id, Dimensions dimensions, BiomeOverlay overlay) {
        BiomeOverlays.Entry entry = new BiomeOverlays.Entry(
            id,
            dimensions,
            overlay,
            PolicyKeys.biomeOverlayEnabled(id)
        );
        checkOpen();

        if (this.entries.stream().anyMatch(existing -> existing.id().equals(id))) {
            throw new IllegalArgumentException("Biome overlay " + id + " is already registered");
        }

        PolicyKeys.register(entry.key());
        this.entries.add(entry);
        this.registered = List.copyOf(this.entries);
    }

    /**
     * Returns the overlays, in registration order.
     *
     * @return the overlays
     */
    public List<BiomeOverlays.Entry> registered() {
        return this.registered;
    }

    /**
     * Returns the overlays that apply in a world, in registration order: those registered for it and switched on in
     * its policy.
     *
     * @param world the server world
     * @return the overlays
     */
    public List<BiomeOverlay> applying(World world) {
        List<BiomeOverlay> applying = new ArrayList<>();
        UndergroundPolicy policy = null;

        for (BiomeOverlays.Entry entry : this.registered) {
            if (!entry.dimensions().contains(world)) {
                continue;
            }

            if (policy == null) {
                policy = CCAPI.getPolicy(world);
            }

            if (policy.get(entry.key())) {
                applying.add(entry.overlay());
            }
        }

        return List.copyOf(applying);
    }
}
