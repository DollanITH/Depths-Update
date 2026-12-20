package sayys.ccapi.platform.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.CountPlacement;
import sayys.ccapi.api.placement.FeatureReach;
import sayys.ccapi.api.placement.FeatureScope;
import sayys.ccapi.api.placement.GenerationStep;
import sayys.ccapi.api.placement.HeightRangePlacement;
import sayys.ccapi.api.placement.InSquarePlacement;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.placement.RarityFilter;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.policy.PolicyResolver;

class PlacementNumbersTest {
    private static final ResourceLocation ID = new ResourceLocation("test", "room");
    private static final PlacedFeature ROOM = PlacedFeature.of(
        (context, random, origin) -> true,
        CountPlacement.of(10),
        InSquarePlacement.spread(),
        HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.top())
    );
    private static final PlacedFeatures.Entry ENTRY = new PlacedFeatures.Entry(
        ID,
        GenerationStep.UNDERGROUND_STRUCTURES,
        ROOM,
        FeatureScope.dimensions(0),
        FeatureReach.POPULATION
    );

    private static UndergroundPolicy policy(PolicyValues values) {
        return PolicyResolver.resolve(
            List.of(values),
            List.of(PolicyKeys.placementCount(ID), PolicyKeys.placementMinY(ID), PolicyKeys.placementMaxY(ID)),
            -64,
            384
        );
    }

    @Test
    void registeredNumbersStayWithoutPolicy() {
        assertSame(ROOM, PlacementNumbers.of(policy(new PolicyValues()), ENTRY));
    }

    @Test
    void thePolicySetsCountAndBounds() {
        PolicyValues values = new PolicyValues();
        values.set(PolicyKeys.placementCount(ID), OptionalInt.of(4));
        values.set(PolicyKeys.placementMinY(ID), OptionalInt.of(-58));
        values.set(PolicyKeys.placementMaxY(ID), OptionalInt.of(-1));
        PlacedFeature tuned = PlacementNumbers.of(policy(values), ENTRY);

        assertEquals(4, ((CountPlacement) tuned.placement().get(0)).count().sample(new Random()));
        assertSame(ROOM.placement().get(1), tuned.placement().get(1));

        HeightRangePlacement range = (HeightRangePlacement) tuned.placement().get(2);
        Random random = new Random(1L);
        WorldGenerationContext context = new WorldGenerationContext(-64, 384, 63);

        for (int i = 0; i < 500; i++) {
            int y = range.height().sample(random, context);
            assertTrue(y >= -58 && y <= -1, "y " + y);
        }
    }

    @Test
    void thePolicySetsRarity() {
        ResourceLocation id = new ResourceLocation("test", "geode");
        PlacedFeature geode = PlacedFeature.of(
            (context, random, origin) -> true,
            RarityFilter.onAverageOnceEvery(24),
            InSquarePlacement.spread()
        );
        PlacedFeatures.Entry entry = new PlacedFeatures.Entry(
            id,
            GenerationStep.LOCAL_MODIFICATIONS,
            geode,
            FeatureScope.dimensions(0),
            FeatureReach.REGION
        );
        PolicyValues values = new PolicyValues();
        values.set(PolicyKeys.placementRarity(id), OptionalInt.of(48));
        PlacedFeature tuned = PlacementNumbers.of(
            PolicyResolver.resolve(List.of(values), List.of(PolicyKeys.placementRarity(id)), -64, 384),
            entry
        );

        assertEquals(48, ((RarityFilter) tuned.placement().get(0)).chance());
        assertSame(geode.placement().get(1), tuned.placement().get(1));
    }
}
