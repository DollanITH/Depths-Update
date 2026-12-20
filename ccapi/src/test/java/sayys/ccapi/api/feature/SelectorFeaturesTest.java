package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.Weighted;

class SelectorFeaturesTest {
    private static final BlockPos ORIGIN = new BlockPos(3, 40, 7);

    /** A feature that records where it was placed and answers as told. */
    private static PlacedFeature recording(String name, boolean result, List<String> trace) {
        return PlacedFeature.of((context, random, origin) -> {
            trace.add(name + "@" + origin.getX() + "," + origin.getY() + "," + origin.getZ());

            return result;
        });
    }

    @Test
    void sequencePlacesInOrderAtTheSameOrigin() {
        List<String> trace = new ArrayList<>();
        SequenceFeature sequence = SequenceFeature.of(recording("lake", true, trace), recording("block", true, trace));

        assertTrue(sequence.place(null, new Random(1), ORIGIN));
        assertEquals(List.of("lake@3,40,7", "block@3,40,7"), trace);
    }

    @Test
    void sequenceStopsAtTheFirstFeatureThatPlacesNothing() {
        List<String> trace = new ArrayList<>();
        SequenceFeature sequence = SequenceFeature.of(recording("lake", false, trace), recording("block", true, trace));

        assertFalse(sequence.place(null, new Random(1), ORIGIN));
        assertEquals(List.of("lake@3,40,7"), trace);
    }

    @Test
    void sequenceNeedsAFeature() {
        assertThrows(IllegalArgumentException.class, () -> new SequenceFeature(List.of()));
    }

    @Test
    void weightedSelectorChoosesByWeight() {
        List<String> trace = new ArrayList<>();
        WeightedRandomSelectorFeature selector = new WeightedRandomSelectorFeature(
            List.of(
                new Weighted<>(recording("small", true, trace), 200),
                new Weighted<>(recording("medium", true, trace), 90),
                new Weighted<>(recording("never", true, trace), 0)
            )
        );
        Random random = new Random(42);

        for (int i = 0; i < 29_000; i++) {
            assertTrue(selector.place(null, random, ORIGIN));
        }

        long small = trace.stream().filter(entry -> entry.startsWith("small")).count();
        long never = trace.stream().filter(entry -> entry.startsWith("never")).count();

        assertEquals(0, never);
        assertEquals(20_000, small, 500);
    }

    @Test
    void weightedSelectorPassesOnTheResult() {
        List<String> trace = new ArrayList<>();
        WeightedRandomSelectorFeature selector = new WeightedRandomSelectorFeature(
            List.of(new Weighted<>(recording("only", false, trace), 1))
        );

        assertFalse(selector.place(null, new Random(1), ORIGIN));
    }

    @Test
    void weightedSelectorNeedsAPositiveWeight() {
        assertThrows(IllegalArgumentException.class, () -> new WeightedRandomSelectorFeature(List.of()));
        assertThrows(
            IllegalArgumentException.class,
            () -> new WeightedRandomSelectorFeature(
                List.of(new Weighted<>(recording("zero", true, new ArrayList<>()), 0))
            )
        );
    }
}
