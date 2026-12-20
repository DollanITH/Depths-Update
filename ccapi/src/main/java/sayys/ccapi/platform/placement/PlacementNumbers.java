package sayys.ccapi.platform.placement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.WeakHashMap;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.placement.CountPlacement;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.HeightRangePlacement;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.placement.PlacementModifier;
import sayys.ccapi.api.placement.RarityFilter;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;

/**
 * Placed features with the count, rarity and height range a world's policy sets for them: the first count placement,
 * rarity filter and height range of a feature take the policy's numbers, the rest stays as registered.
 */
final class PlacementNumbers {
    private static final Map<UndergroundPolicy, Map<ResourceLocation, PlacedFeature>> TUNED = new WeakHashMap<>();

    private PlacementNumbers() {}

    static PlacedFeature of(UndergroundPolicy policy, PlacedFeatures.Entry entry) {
        synchronized (TUNED) {
            return TUNED.computeIfAbsent(policy, ignored -> new HashMap<>())
                .computeIfAbsent(entry.id(), id -> tune(policy, entry));
        }
    }

    private static PlacedFeature tune(UndergroundPolicy policy, PlacedFeatures.Entry entry) {
        List<PlacementModifier> modifiers = new ArrayList<>(entry.feature().placement());
        boolean changed = false;
        boolean countDone = false;
        boolean rarityDone = false;
        boolean rangeDone = false;

        for (int i = 0; i < modifiers.size(); i++) {
            PlacementModifier modifier = modifiers.get(i);

            if (!countDone && modifier instanceof CountPlacement) {
                countDone = true;
                OptionalInt count = policy.get(PolicyKeys.placementCount(entry.id()));

                if (count.isPresent()) {
                    modifiers.set(i, CountPlacement.of(Math.max(0, count.getAsInt())));
                    changed = true;
                }
            } else if (!rarityDone && modifier instanceof RarityFilter) {
                rarityDone = true;
                OptionalInt rarity = policy.get(PolicyKeys.placementRarity(entry.id()));

                if (rarity.isPresent()) {
                    modifiers.set(i, RarityFilter.onAverageOnceEvery(Math.max(1, rarity.getAsInt())));
                    changed = true;
                }
            } else if (!rangeDone
                && modifier instanceof HeightRangePlacement range
                && range.height().withBounds(null, null) != null) {
                rangeDone = true;
                OptionalInt minY = policy.get(PolicyKeys.placementMinY(entry.id()));
                OptionalInt maxY = policy.get(PolicyKeys.placementMaxY(entry.id()));

                if (minY.isPresent() || maxY.isPresent()) {
                    HeightProvider moved = range.height()
                        .withBounds(
                            minY.isPresent() ? VerticalAnchor.absolute(minY.getAsInt()) : null,
                            maxY.isPresent() ? VerticalAnchor.absolute(maxY.getAsInt()) : null
                        );
                    modifiers.set(i, HeightRangePlacement.of(moved));
                    changed = true;
                }
            }
        }

        return changed ? new PlacedFeature(entry.feature().feature(), modifiers) : entry.feature();
    }
}
