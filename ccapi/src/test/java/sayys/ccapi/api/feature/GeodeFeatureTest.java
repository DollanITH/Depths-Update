package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.placement.BlockStateProvider;

class GeodeFeatureTest {
    private static final GeodeFeature.Settings SETTINGS = GeodeFeature.Settings.AMETHYST;

    @Test
    void shiftsMoveSpansInsideByTheLeastDistance() {
        assertEquals(0, GeodeFeature.shift(5, 20, 1, 30));
        assertEquals(3, GeodeFeature.shift(-2, 10, 1, 30));
        assertEquals(-4, GeodeFeature.shift(20, 34, 1, 30));
        assertEquals(Integer.MIN_VALUE, GeodeFeature.shift(0, 40, 1, 30));
    }

    @Test
    void geodesAreHollowLayeredAndFitThePopulationArea() {
        GeodeFeature feature = new GeodeFeature(dummyMaterials(), SETTINGS);
        Noise noise = GeodeFeature.NOISE.create(RandomSource.legacy(7L));
        GeodeFeature.Point[] points = {
            new GeodeFeature.Point(4, 5, 6, 1),
            new GeodeFeature.Point(6, 4, 5, 2),
            new GeodeFeature.Point(5, 6, 4, 1)};
        double adjustment = 3.0 / 6.0;
        GeodeFeature.Thresholds thresholds = new GeodeFeature.Thresholds(
            1.0 / Math.sqrt(1.7),
            1.0 / Math.sqrt(2.2 + adjustment),
            1.0 / Math.sqrt(3.2 + adjustment),
            1.0 / Math.sqrt(4.2 + adjustment),
            1.0 / Math.sqrt(2.25)
        );
        byte[] layers = feature.layers(noise, BlockPos.ORIGIN, points, new GeodeFeature.Point[0], false, thresholds);
        int size = SETTINGS.maxGenOffset() - SETTINGS.minGenOffset() + 1;
        int centre = (5 - SETTINGS.minGenOffset()) * (size * size + size + 1);
        int lowX = Integer.MAX_VALUE;
        int highX = Integer.MIN_VALUE;
        boolean inner = false;
        boolean outer = false;

        for (int i = 0; i < layers.length; i++) {
            if (layers[i] == GeodeFeature.NONE) {
                continue;
            }

            int dx = i % size;
            lowX = Math.min(lowX, dx);
            highX = Math.max(highX, dx);
            inner |= layers[i] == GeodeFeature.INNER;
            outer |= layers[i] == GeodeFeature.OUTER;
        }

        assertEquals(GeodeFeature.FILLING, layers[centre], "the inside is filling");
        assertTrue(inner && outer, "inner and outer layers exist");
        assertTrue(highX - lowX + 2 <= 29, "a geode spans less than the population area: " + (highX - lowX + 1));
    }

    private static GeodeFeature.Materials dummyMaterials() {
        BlockStateProvider any = (random, pos) -> null;

        return new GeodeFeature.Materials(any, any, any, any, any, List.of(), state -> false, state -> false);
    }
}
