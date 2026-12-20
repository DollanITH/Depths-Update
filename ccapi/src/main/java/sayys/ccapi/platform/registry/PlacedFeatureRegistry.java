package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.placement.CountPlacement;
import sayys.ccapi.api.placement.HeightRangePlacement;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.placement.RarityFilter;
import sayys.ccapi.api.policy.PolicyKeys;

/** The features behind {@link PlacedFeatures}, in the order of their generation steps, then of registration. */
public final class PlacedFeatureRegistry extends Registry {
    private final Map<ResourceLocation, PlacedFeatures.Entry> entries = new LinkedHashMap<>();
    private volatile List<PlacedFeatures.Entry> ordered = List.of();

    /** Creates an empty, open registry. */
    public PlacedFeatureRegistry() {
        super("Features have to be registered before a server loads its worlds");
    }

    /**
     * Registers a feature, and the policy keys of the numbers its placement lets the policy set.
     *
     * @param entry the feature
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a feature of the same id is registered
     */
    public synchronized void register(PlacedFeatures.Entry entry) {
        ResourceLocation id = entry.id();
        checkOpen();

        if (this.entries.containsKey(id)) {
            throw new IllegalArgumentException("Feature " + id + " is already registered");
        }

        this.entries.put(id, entry);
        PolicyKeys.register(PolicyKeys.placement(id));

        // Numbers the policy can set: the count of its first count placement, the bounds of its first height range.
        if (entry.feature().placement().stream().anyMatch(CountPlacement.class::isInstance)) {
            PolicyKeys.register(PolicyKeys.placementCount(id));
        }

        if (entry.feature().placement().stream().anyMatch(RarityFilter.class::isInstance)) {
            PolicyKeys.register(PolicyKeys.placementRarity(id));
        }

        if (entry.feature()
            .placement()
            .stream()
            .anyMatch(m -> m instanceof HeightRangePlacement range && range.height().withBounds(null, null) != null)) {
            PolicyKeys.register(PolicyKeys.placementMinY(id));
            PolicyKeys.register(PolicyKeys.placementMaxY(id));
        }

        List<PlacedFeatures.Entry> sorted = new ArrayList<>(this.entries.values());
        sorted.sort(Comparator.comparing(PlacedFeatures.Entry::step));
        this.ordered = List.copyOf(sorted);
    }

    /**
     * Returns the features, in the order they generate.
     *
     * @return the features
     */
    public List<PlacedFeatures.Entry> registered() {
        return this.ordered;
    }
}
