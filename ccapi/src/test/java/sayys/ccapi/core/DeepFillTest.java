package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Random;

import org.junit.jupiter.api.Test;

class DeepFillTest {
    private static final String BEDROCK = "bedrock";
    private static final String STONE = "stone";

    @Test
    void floorIsBedrockAndNeverHigherThanTheFloorLayers() {
        Random rand = new Random(1L);

        for (int i = 0; i < 1000; i++) {
            assertEquals(BEDROCK, DeepFill.floorAt(-64, -64, rand, BEDROCK, STONE));
            assertNotEquals(BEDROCK, DeepFill.floorAt(-64 + DeepFill.BEDROCK_LAYERS, -64, rand, BEDROCK, STONE));
        }
    }

    @Test
    void fillerFillsUpToZero() {
        Random rand = new Random(2L);

        for (int y = -59; y < 0; y++) {
            assertEquals(STONE, DeepFill.floorAt(y, -64, rand, BEDROCK, STONE), "y " + y);
        }
    }

    @Test
    void terrainAtOrAboveZeroIsKept() {
        Random rand = new Random(4L);

        for (int y = 0; y < 256; y++) {
            assertNull(DeepFill.floorAt(y, -64, rand, BEDROCK, STONE), "y " + y);
        }
    }

    @Test
    void plainFillUsesOneFillerOnABedrockFloor() {
        Random rand = new Random(6L);

        assertEquals(BEDROCK, DeepFill.floorAt(-64, -64, rand, BEDROCK, "netherrack"));
        assertEquals("netherrack", DeepFill.floorAt(-30, -64, rand, BEDROCK, "netherrack"));
        assertNull(DeepFill.floorAt(0, -64, rand, BEDROCK, "netherrack"));
    }
}
