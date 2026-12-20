package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import java.util.Random;

import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.IntProvider;

class CaveFeatureProvidersTest {
    @Test
    void floatProvidersStayInTheirRanges() {
        Random random = new Random(1);
        FloatProvider uniform = FloatProvider.uniform(0.3F, 0.7F);
        FloatProvider normal = FloatProvider.clampedNormal(0.1F, 0.3F, 0.1F, 0.9F);
        FloatProvider trapezoid = FloatProvider.trapezoid(0.0F, 2.0F, 1.0F);
        int atMin = 0;

        for (int i = 0; i < 10000; i++) {
            float value = uniform.sample(random);
            assertTrue(value >= 0.3F && value < 0.7F, "uniform " + value);

            float wet = normal.sample(random);
            assertTrue(wet >= 0.1F && wet <= 0.9F, "normal " + wet);
            atMin += wet == 0.1F ? 1 : 0;

            float sample = trapezoid.sample(random);
            assertTrue(sample >= 0.0F && sample <= 2.0F, "trapezoid " + sample);
        }

        // Half of a normal around its lower clamp lands on the clamp, as in vanilla's dripstone wetness.
        assertEquals(0.5, atMin / 10000.0, 0.03);
        assertEquals(0.25F, FloatProvider.constant(0.25F).sample(random));
        assertThrows(IllegalArgumentException.class, () -> FloatProvider.uniform(1.0F, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> FloatProvider.trapezoid(0.0F, 1.0F, 2.0F));
    }

    @Test
    void clampedNormalIntsTruncateWithinTheirRange() {
        Random random = new Random(2);
        IntProvider offset = IntProvider.clampedNormal(0.0F, 3.0F, -10, 10);
        int sum = 0;

        for (int i = 0; i < 10000; i++) {
            int value = offset.sample(random);
            assertTrue(value >= -10 && value <= 10);
            sum += value;
        }

        assertEquals(0.0, sum / 10000.0, 0.1);
        assertEquals(-10, offset.minInclusive());
        assertEquals(10, offset.maxInclusive());
    }

    @Test
    void columnsMeasureTheOpenBlocksBetweenTheirEdges() {
        Column range = new Column(OptionalInt.of(10), OptionalInt.of(15));

        assertEquals(OptionalInt.of(4), range.height());
        assertEquals(OptionalInt.empty(), new Column(OptionalInt.of(10), OptionalInt.empty()).height());
        assertEquals(OptionalInt.of(5), range.withFloor(OptionalInt.of(9)).height());
        assertThrows(IllegalArgumentException.class, () -> new Column(OptionalInt.of(15), OptionalInt.of(15)));
    }

    @Test
    void caveSurfacesPointAwayFromTheCave() {
        assertEquals(EnumFacing.DOWN, CaveSurface.FLOOR.direction());
        assertEquals(EnumFacing.UP, CaveSurface.CEILING.direction());
        assertEquals(-1, CaveSurface.FLOOR.y());
    }

    @Test
    void clampedMapFollowsVanilla() {
        assertEquals(4.0, Speleothems.clampedMap(0.0, 0.0, 8.0, 4.0, 0.0));
        assertEquals(2.0, Speleothems.clampedMap(4.0, 0.0, 8.0, 4.0, 0.0));
        assertEquals(0.0, Speleothems.clampedMap(12.0, 0.0, 8.0, 4.0, 0.0));
        assertEquals(1.0F, Speleothems.clampedMap(5.0F, 0.0F, 3.0F, 0.1F, 1.0F));
    }
}
