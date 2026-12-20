package sayys.ccapi.platform.underground;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.underground.SpringHeight;

class SpringsTest {
    private static final WorldGenerationContext CONTEXT = new WorldGenerationContext(-64, 384, 63);

    @Test
    void classicHeightsDrawAs1122() {
        Random ours = new Random(3);
        Random vanilla = new Random(3);

        for (int i = 0; i < 1000; i++) {
            assertEquals(
                vanilla.nextInt(vanilla.nextInt(248) + 8),
                Springs.y(ours, CONTEXT, 0, 256, SpringHeight.CLASSIC_WATER)
            );
            assertEquals(
                vanilla.nextInt(vanilla.nextInt(vanilla.nextInt(240) + 8) + 8),
                Springs.y(ours, CONTEXT, 0, 256, SpringHeight.CLASSIC_LAVA)
            );
        }
    }

    @Test
    void everyHeightLiesInItsRange() {
        Random random = new Random(5);

        for (SpringHeight height : SpringHeight.values()) {
            for (int i = 0; i < 1000; i++) {
                int y = Springs.y(random, CONTEXT, -64, 193, height);
                assertTrue(y >= -64 && y < 193, height + ": " + y);
            }
        }
    }
}
