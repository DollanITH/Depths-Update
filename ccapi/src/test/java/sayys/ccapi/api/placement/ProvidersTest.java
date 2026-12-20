package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class ProvidersTest {
    private static final WorldGenerationContext MODERN = new WorldGenerationContext(-64, 384, 63);
    private static final WorldGenerationContext VANILLA = new WorldGenerationContext(0, 256, 63);

    /** A random returning scripted values from {@code nextInt(bound)}, checking each against its bound. */
    private static final class ScriptedRandom extends Random {
        private final Deque<Integer> values = new ArrayDeque<>();
        private final Deque<Integer> bounds = new ArrayDeque<>();

        ScriptedRandom(int... values) {
            for (int value : values) {
                this.values.add(value);
            }
        }

        @Override
        public int nextInt(int bound) {
            this.bounds.add(bound);
            int value = this.values.remove();

            assertTrue(value >= 0 && value < bound, "Scripted " + value + " outside bound " + bound);

            return value;
        }
    }

    @Test
    void anchorsResolveLikeModernVanilla() {
        assertEquals(-64, VerticalAnchor.bottom().resolveY(MODERN));
        assertEquals(319, VerticalAnchor.top().resolveY(MODERN));
        assertEquals(-58, VerticalAnchor.aboveBottom(6).resolveY(MODERN));
        assertEquals(311, VerticalAnchor.belowTop(8).resolveY(MODERN));
        assertEquals(55, VerticalAnchor.relativeToSeaLevel(-8).resolveY(MODERN));
        assertEquals(30, VerticalAnchor.absolute(30).resolveY(MODERN));
        assertEquals(0, VerticalAnchor.bottom().resolveY(VANILLA));
        assertEquals(255, VerticalAnchor.top().resolveY(VANILLA));
    }

    @Test
    void uniformHeightCoversItsRange() {
        ScriptedRandom random = new ScriptedRandom(0, 80);
        HeightProvider height = HeightProvider.uniform(VerticalAnchor.absolute(-24), VerticalAnchor.absolute(56));

        assertEquals(-24, height.sample(random, MODERN));
        assertEquals(56, height.sample(random, MODERN));
        assertEquals(List.of(81, 81), List.copyOf(random.bounds));
    }

    @Test
    void triangleAddsTwoHalves() {
        // triangle(-24, 56): range 80, plateau start 40, plateau end 40.
        ScriptedRandom random = new ScriptedRandom(10, 30);
        HeightProvider height = HeightProvider.triangle(VerticalAnchor.absolute(-24), VerticalAnchor.absolute(56));

        assertEquals(-24 + 10 + 30, height.sample(random, MODERN));
        assertEquals(List.of(41, 41), List.copyOf(random.bounds));
    }

    @Test
    void trapezoidWithWidePlateauIsUniform() {
        ScriptedRandom random = new ScriptedRandom(5);
        HeightProvider height = HeightProvider.trapezoid(VerticalAnchor.absolute(0), VerticalAnchor.absolute(10), 10);

        assertEquals(5, height.sample(random, MODERN));
        assertEquals(List.of(11), List.copyOf(random.bounds));
    }

    @Test
    void emptyRangeSamplesItsLowerBound() {
        HeightProvider height = HeightProvider.uniform(VerticalAnchor.absolute(10), VerticalAnchor.absolute(5));

        assertEquals(10, height.sample(new ScriptedRandom(), MODERN));
    }

    @Test
    void biasedToBottomHeightFollowsModernFormula() {
        // max - min - inner + 1 = 10 - 0 - 1 + 1 = 10; limit = 4; result = nextInt(limit + inner) + min.
        ScriptedRandom random = new ScriptedRandom(4, 3);
        HeightProvider height = HeightProvider.biasedToBottom(
            VerticalAnchor.absolute(0),
            VerticalAnchor.absolute(10),
            1
        );

        assertEquals(3, height.sample(random, MODERN));
        assertEquals(List.of(10, 5), List.copyOf(random.bounds));
    }

    @Test
    void veryBiasedToBottomHeightFollowsModernFormula() {
        // upper = nextInt(1, 10) = 1 + 6; biasedUpper = nextInt(0, 6) = 2; result = nextInt(0, 2) = 1.
        ScriptedRandom random = new ScriptedRandom(6, 2, 1);
        HeightProvider height = HeightProvider.veryBiasedToBottom(
            VerticalAnchor.absolute(0),
            VerticalAnchor.absolute(10),
            1
        );

        assertEquals(1, height.sample(random, MODERN));
        assertEquals(List.of(10, 7, 3), List.copyOf(random.bounds));
    }

    @Test
    void intProvidersFollowModernFormulas() {
        assertEquals(7, IntProvider.constant(7).sample(new ScriptedRandom()));
        assertEquals(3, IntProvider.uniform(1, 5).sample(new ScriptedRandom(2)));
        assertEquals(1 + 2, IntProvider.biasedToBottom(1, 5).sample(new ScriptedRandom(3, 2)));
        assertEquals(1 + 1, IntProvider.veryBiasedToBottom(1, 5).sample(new ScriptedRandom(3, 2, 1)));
        // Symmetric triangle: nextInt(max + 1) - nextInt(max + 1).
        assertEquals(-2, IntProvider.trapezoid(-3, 3, 0).sample(new ScriptedRandom(1, 3)));
        assertEquals(5, IntProvider.clamped(IntProvider.constant(9), 0, 5).sample(new ScriptedRandom()));
    }

    @Test
    void clampedReportsItsEffectiveRange() {
        IntProvider clamped = IntProvider.clamped(IntProvider.uniform(-4, 20), 0, 8);

        assertEquals(0, clamped.minInclusive());
        assertEquals(8, clamped.maxInclusive());
    }

    @Test
    void weightedChoicesFollowTheirWeights() {
        List<Weighted<IntProvider>> entries = List.of(
            new Weighted<>(IntProvider.constant(1), 3),
            new Weighted<>(IntProvider.constant(2), 1)
        );
        IntProvider weighted = IntProvider.weighted(entries);

        assertEquals(1, weighted.sample(new ScriptedRandom(2)));
        assertEquals(2, weighted.sample(new ScriptedRandom(3)));
        assertEquals(1, weighted.minInclusive());
        assertEquals(2, weighted.maxInclusive());
        assertThrows(
            IllegalArgumentException.class,
            () -> IntProvider.weighted(List.of(new Weighted<>(IntProvider.constant(1), 0)))
        );
    }

    @Test
    void samplesStayWithinTheirRanges() {
        Random random = new Random(20261019L);
        HeightProvider[] heights = {
            HeightProvider.uniform(VerticalAnchor.bottom(), VerticalAnchor.top()),
            HeightProvider.triangle(VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80)),
            HeightProvider.trapezoid(VerticalAnchor.absolute(-16), VerticalAnchor.absolute(112), 32),
            HeightProvider.biasedToBottom(VerticalAnchor.bottom(), VerticalAnchor.absolute(0), 8),
            HeightProvider.veryBiasedToBottom(VerticalAnchor.bottom(), VerticalAnchor.absolute(0), 8),};
        int[][] bounds = {{-64, 319}, {-144, 16}, {-16, 112}, {-64, 0}, {-64, 6}};

        for (int i = 0; i < heights.length; i++) {
            for (int sample = 0; sample < 10000; sample++) {
                int y = heights[i].sample(random, MODERN);

                assertTrue(y >= bounds[i][0] && y <= bounds[i][1], heights[i] + " sampled " + y);
            }
        }

        IntProvider trapezoid = IntProvider.trapezoid(2, 9, 3);

        for (int sample = 0; sample < 10000; sample++) {
            int value = trapezoid.sample(random);

            assertTrue(value >= 2 && value <= 9, "trapezoid sampled " + value);
        }
    }

    @Test
    void invalidRangesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> IntProvider.uniform(5, 1));
        assertThrows(IllegalArgumentException.class, () -> IntProvider.trapezoid(0, 4, 5));
        assertThrows(
            IllegalArgumentException.class,
            () -> HeightProvider.biasedToBottom(VerticalAnchor.bottom(), VerticalAnchor.top(), 0)
        );
        assertThrows(IllegalArgumentException.class, () -> new WorldGenerationContext(0, 0, 63));
    }
}
