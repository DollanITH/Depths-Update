package sayys.ccapi.api.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.Climate.Entry;
import sayys.ccapi.api.biome.Climate.Parameter;
import sayys.ccapi.api.biome.Climate.ParameterList;
import sayys.ccapi.api.biome.Climate.ParameterPoint;

class ClimateTest {
    private static final Parameter FULL = Parameter.span(-1.0F, 1.0F);

    private static ParameterPoint underground(Parameter humidity) {
        return Climate.parameters(FULL, humidity, FULL, FULL, Parameter.span(0.2F, 0.9F), FULL, 0.0F);
    }

    private static ParameterPoint surface(float depth) {
        return Climate.parameters(FULL, FULL, FULL, FULL, Parameter.point(depth), FULL, 0.0F);
    }

    @Test
    void parametersQuantizeAsVanilla() {
        assertEquals(7000L, Climate.quantizeCoord(0.7F));
        assertEquals(-10000L, Parameter.span(-1.0F, 1.0F).min());
        assertEquals(0L, Parameter.span(0.2F, 0.9F).distance(Climate.quantizeCoord(0.5F)));
        assertEquals(1000L, Parameter.span(0.2F, 0.9F).distance(Climate.quantizeCoord(1.0F)));
        assertEquals(2000L, Parameter.span(0.2F, 0.9F).distance(0L));
        assertThrows(IllegalArgumentException.class, () -> Parameter.span(0.5F, 0.1F));
    }

    @Test
    void fitnessIsTheSumOfSquares() {
        ParameterPoint point = underground(Parameter.span(0.7F, 1.0F));

        assertEquals(0L, point.fitness(Climate.target(0.3F, 0.8F, 0.0F, 0.0F, 0.5F, 0.0F)));
        assertEquals(1000L * 1000L + 1000L * 1000L, point.fitness(Climate.target(0.3F, 0.6F, 0.0F, 0.0F, 1.0F, 0.0F)));
    }

    @Test
    void theNearestPointWinsAndTiesKeepTheFirst() {
        ParameterList<String> list = new ParameterList<>(
            List.of(
                new Entry<>(surface(0.0F), "surface"),
                new Entry<>(surface(1.0F), "surface"),
                new Entry<>(underground(Parameter.span(0.7F, 1.0F)), "lush")
            )
        );

        assertEquals("lush", list.findValue(Climate.target(0.0F, 0.8F, 0.0F, 0.0F, 0.5F, 0.0F)));
        assertEquals("surface", list.findValue(Climate.target(0.0F, 0.8F, 0.0F, 0.0F, 0.05F, 0.0F)));
        assertEquals(
            "surface",
            list.findValue(Climate.target(0.0F, 0.8F, 0.0F, 0.0F, 0.1F, 0.0F)),
            "a tie keeps the first"
        );
        assertEquals("surface", list.findValue(Climate.target(0.0F, -0.5F, 0.0F, 0.0F, 0.5F, 0.0F)));
        // Past its span by less than the distance to the surface points, a cave biome still wins, as in vanilla.
        assertEquals("lush", list.findValue(Climate.target(0.0F, 0.4F, 0.0F, 0.0F, 0.55F, 0.0F)));
        assertThrows(IllegalArgumentException.class, () -> new ParameterList<>(List.of()));
    }

    @Test
    void classicClimateIsSeededAndBounded() {
        ClassicClimate first = new ClassicClimate(1234L);
        ClassicClimate again = new ClassicClimate(1234L);
        ClassicClimate other = new ClassicClimate(1235L);
        int differing = 0;

        for (int i = 0; i < 400; i++) {
            Climate.TargetPoint target = first.sample(i * 7, -i * 3, 0.5F);

            assertEquals(target, again.sample(i * 7, -i * 3, 0.5F));
            assertEquals(5000L, target.depth());
            assertTrue(Math.abs(target.humidity()) < 20000L, target.toString());

            if (!target.equals(other.sample(i * 7, -i * 3, 0.5F))) {
                differing++;
            }
        }

        assertNotEquals(0, differing);
    }

    @Test
    void depthIsBlocksBelowTheSurfaceOver128() {
        assertEquals(0.0F, ClassicClimate.depth(64.0F, 64));
        assertEquals(0.25F, ClassicClimate.depth(64.0F, 32));
        assertEquals(-0.5F, ClassicClimate.depth(64.0F, 128));
    }

    @Test
    void continentalnessIsGivenAsLandSeesIt() {
        ClassicClimate climate = new ClassicClimate(42L);
        double previous = Double.NEGATIVE_INFINITY;

        for (double value = -1.2; value <= 1.2; value += 0.01) {
            double onLand = climate.asOnLand(value);

            assertTrue(onLand >= previous, "keeps the order at " + value);
            assertTrue(onLand >= ClassicClimate.LAND_CONTINENTALNESS - 1.0E-6, "lies on land at " + value);
            previous = onLand;
        }

        assertEquals(climate.asOnLand(5.0), climate.asOnLand(10.0), 1.0E-9);
        assertTrue(climate.asOnLand(0.9) > 0.9, "the top of the range stays the top");
    }
}
