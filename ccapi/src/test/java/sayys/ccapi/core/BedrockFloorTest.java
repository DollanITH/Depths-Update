package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Random;
import java.util.Set;

import net.minecraft.block.state.IBlockState;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.api.underground.UndergroundSettings.BedrockFloor;
import sayys.ccapi.api.underground.UndergroundSettings.Carver;

class BedrockFloorTest {
    private static final int MIN_Y = -64;

    @Test
    void theVanillaFloorMatchesTheOldFill() {
        Random old = new Random(7);
        Random configured = new Random(7);

        for (int y = MIN_Y; y < 0; y++) {
            String expected = y <= MIN_Y + old.nextInt(DeepFill.BEDROCK_LAYERS) ? "bedrock" : "stone";

            assertEquals(
                expected,
                DeepFill.floorAt(y, MIN_Y, configured, BedrockFloor.VANILLA, configured, "bedrock", "stone")
            );
        }
    }

    @Test
    void everyFloorDrawsTheSameFromTheGeneratorsRandom() {
        BedrockFloor[] floors = {
            BedrockFloor.VANILLA,
            new BedrockFloor(0, false),
            new BedrockFloor(3, true),
            new BedrockFloor(9, false)};

        for (BedrockFloor floor : floors) {
            Random generator = new Random(11);
            Random reference = new Random(11);

            for (int y = MIN_Y; y < 0; y++) {
                DeepFill.floorAt(y, MIN_Y, generator, floor, new Random(y), "bedrock", "stone");
                reference.nextInt(DeepFill.BEDROCK_LAYERS);
            }

            assertEquals(reference.nextLong(), generator.nextLong(), floor.toString());
        }
    }

    @Test
    void flatAndEmptyFloors() {
        Random random = new Random(3);
        BedrockFloor flat = new BedrockFloor(3, true);

        assertEquals("bedrock", DeepFill.floorAt(MIN_Y + 2, MIN_Y, random, flat, random, "bedrock", "stone"));
        assertEquals("stone", DeepFill.floorAt(MIN_Y + 3, MIN_Y, random, flat, random, "bedrock", "stone"));
        assertEquals(
            "stone",
            DeepFill.floorAt(MIN_Y, MIN_Y, random, new BedrockFloor(0, false), random, "bedrock", "stone")
        );
        assertNull(DeepFill.floorAt(5, MIN_Y, random, flat, random, "bedrock", "stone"));
        assertThrows(IllegalArgumentException.class, () -> new BedrockFloor(17, false));
    }

    @Test
    void ceilingsMirrorFloors() {
        Random random = new Random(5);
        BedrockFloor flat = new BedrockFloor(3, true);

        assertEquals(true, DeepFill.ceilingAt(127, 127, flat, random));
        assertEquals(true, DeepFill.ceilingAt(125, 127, flat, random));
        assertEquals(false, DeepFill.ceilingAt(124, 127, flat, random));
        assertEquals(false, DeepFill.ceilingAt(127, 127, new BedrockFloor(0, false), random));

        BedrockFloor thinning = new BedrockFloor(4, false);

        for (int i = 0; i < 100; i++) {
            assertEquals(true, DeepFill.ceilingAt(127, 127, thinning, random));
            assertEquals(false, DeepFill.ceilingAt(123, 127, thinning, random));
        }
    }

    @Test
    void theFilterCoversItsRangesOnly() {
        BedrockFilter.begin(true, false);
        assertEquals(true, BedrockFilter.filters(4));
        assertEquals(false, BedrockFilter.filters(5));
        assertEquals(false, BedrockFilter.filters(127));

        long saved = BedrockFilter.suspend();
        assertEquals(false, BedrockFilter.filters(0));
        BedrockFilter.resume(saved);
        assertEquals(true, BedrockFilter.filters(0));

        BedrockFilter.begin(false, true);
        assertEquals(false, BedrockFilter.filters(0));
        assertEquals(true, BedrockFilter.filters(123));
        assertEquals(false, BedrockFilter.filters(122));

        BedrockFilter.end();
        assertEquals(false, BedrockFilter.active());
    }

    @Test
    void carverStartRangesFollowVanilla() {
        assertEquals(120, Carver.VANILLA_CAVES.startRange());
        assertEquals(40, Carver.VANILLA_RAVINES.startRange());
        assertEquals(8, new Carver(7, 15, 0, 10, 4, 1.0, false).startRange());
        assertThrows(IllegalArgumentException.class, () -> new Carver(0, 15, 0, 128, 4, 1.0, false));
        assertThrows(IllegalArgumentException.class, () -> new Carver(7, 15, 40, 40, 4, 1.0, false));
        assertThrows(IllegalArgumentException.class, () -> new Carver(7, 15, 0, 128, 4, 0.0, false));
        assertEquals(Carver.VANILLA_CAVES, new UndergroundSettings(11, 63, 0, new IBlockState[1], Set.of()).caves());
    }
}
