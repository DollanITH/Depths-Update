package sayys.ccapi.core.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Random;

import org.junit.jupiter.api.Test;

class PlacementSeedsTest {
    @Test
    void decorationSeedFollowsModernFormula() {
        long worldSeed = 20261019L;
        Random random = new Random(worldSeed);
        long xScale = random.nextLong() | 1L;
        long zScale = random.nextLong() | 1L;

        assertEquals((-160L * xScale + 48L * zScale) ^ worldSeed, PlacementSeeds.decorationSeed(worldSeed, -160, 48));
    }

    @Test
    void chunksAndFeaturesGetDistinctSeeds() {
        long origin = PlacementSeeds.decorationSeed(1L, 0, 0);
        long east = PlacementSeeds.decorationSeed(1L, 16, 0);
        long south = PlacementSeeds.decorationSeed(1L, 0, 16);

        assertNotEquals(origin, east);
        assertNotEquals(origin, south);
        assertNotEquals(east, south);
        assertEquals(origin + 5 + 60_000L, PlacementSeeds.featureSeed(origin, 5, 6));
        assertNotEquals(PlacementSeeds.featureSeed(origin, 5, 6), PlacementSeeds.featureSeed(origin, 6, 6));
    }
}
