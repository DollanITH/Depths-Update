package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.underground.UndergroundSettings;

class DeepFillColumnsTest {
    private static final String AIR = "air";
    private static final String BEDROCK = "bedrock";
    private static final String STONE = "stone";
    private static final String WATER = "water";
    private static final int MIN_Y = -64;
    private static final int TOP_Y = 320;

    @Test
    void columnsWithTerrainGetTheirBaseBlockOnAFloor() {
        TestBlocks blocks = terrain(STONE);
        fill(blocks, null);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                assertEquals(BEDROCK, blocks.get(x, MIN_Y, z));

                for (int y = MIN_Y + DeepFill.BEDROCK_LAYERS; y < 0; y++) {
                    assertEquals(STONE, blocks.get(x, y, z), "y " + y);
                }
            }
        }
    }

    @Test
    void emptyColumnsAreLeftAlone() {
        TestBlocks blocks = new TestBlocks();
        blocks.set(3, 40, 5, STONE);
        fill(blocks, null);

        for (int y = MIN_Y; y < 0; y++) {
            assertEquals(AIR, blocks.get(3, y, 5));
            assertEquals(AIR, blocks.get(0, y, 0));
        }
    }

    @Test
    void baseBlockIsTheFirstSolidBlockAboveTheGeneratorsFloor() {
        TestBlocks blocks = terrain("sandstone");
        blocks.set(2, 0, 2, BEDROCK);
        blocks.set(4, 0, 4, WATER);
        blocks.set(4, 1, 4, "netherrack");
        fill(blocks, null);

        assertEquals("sandstone", blocks.get(2, -1, 2));
        assertEquals("netherrack", blocks.get(4, -1, 4));
    }

    @Test
    void columnsWithoutSolidBlocksFillWithStone() {
        TestBlocks blocks = new TestBlocks();
        blocks.set(1, 3, 1, WATER);
        fill(blocks, null);

        assertEquals(STONE, blocks.get(1, -1, 1));
    }

    @Test
    void fillerReplacesTheBaseBlock() {
        TestBlocks blocks = terrain("sandstone");
        fill(blocks, "granite");

        assertEquals("granite", blocks.get(7, -10, 7));
    }

    @Test
    void generatorsFloorBecomesTheBaseBlock() {
        TestBlocks blocks = terrain(STONE);

        for (int y = 0; y < DeepFill.BEDROCK_LAYERS; y++) {
            blocks.set(6, y, 6, BEDROCK);
        }

        fill(blocks, null);

        for (int y = 0; y < DeepFill.BEDROCK_LAYERS; y++) {
            assertEquals(STONE, blocks.get(6, y, 6), "y " + y);
        }
    }

    @Test
    void keptGeneratorFloorStaysAndNoFloorIsAdded() {
        TestBlocks blocks = terrain(STONE);
        blocks.set(6, 0, 6, BEDROCK);
        DeepFillColumns.fill(
            blocks,
            1,
            -3,
            MIN_Y,
            TOP_Y,
            new UndergroundSettings.BedrockFloor(0, false),
            true,
            BEDROCK,
            null,
            STONE
        );

        assertEquals(BEDROCK, blocks.get(6, 0, 6));
        assertEquals(STONE, blocks.get(6, MIN_Y, 6));
    }

    @Test
    void floorLiesAtTheBottomOfColumnsWithABottomBlock() {
        TestBlocks blocks = new TestBlocks();

        for (int y = MIN_Y; y < 0; y++) {
            blocks.set(2, y, 2, STONE);
        }

        DeepFillColumns.placeFloor(blocks, 1, -3, MIN_Y, UndergroundSettings.BedrockFloor.VANILLA, BEDROCK);

        assertEquals(BEDROCK, blocks.get(2, MIN_Y, 2));
        assertEquals(STONE, blocks.get(2, MIN_Y + DeepFill.BEDROCK_LAYERS, 2));
        assertEquals(AIR, blocks.get(3, MIN_Y, 3));
    }

    @Test
    void flatFloorCoversItsLayers() {
        TestBlocks blocks = terrain(STONE);
        blocks.set(4, MIN_Y, 4, STONE);
        DeepFillColumns.placeFloor(blocks, 0, 0, MIN_Y, new UndergroundSettings.BedrockFloor(3, true), BEDROCK);

        assertEquals(BEDROCK, blocks.get(4, MIN_Y + 2, 4));
        assertEquals(AIR, blocks.get(4, MIN_Y + 3, 4));
    }

    @Test
    void terrainAboveTheFloorIsKept() {
        TestBlocks blocks = terrain(STONE);
        blocks.set(8, 10, 8, AIR);
        blocks.set(8, 11, 8, WATER);
        fill(blocks, null);

        assertEquals(AIR, blocks.get(8, 10, 8));
        assertEquals(WATER, blocks.get(8, 11, 8));
        assertEquals(STONE, blocks.get(8, 12, 8));
    }

    @Test
    void floorPatternDependsOnlyOnTheChunk() {
        TestBlocks first = terrain(STONE);
        TestBlocks second = terrain(STONE);
        TestBlocks other = terrain(STONE);
        fill(first, null);
        fill(second, null);
        DeepFillColumns.fill(
            other,
            4,
            2,
            MIN_Y,
            TOP_Y,
            UndergroundSettings.BedrockFloor.VANILLA,
            false,
            BEDROCK,
            null,
            STONE
        );

        assertEquals(first.blocks, second.blocks);
        assertTrue(!first.blocks.equals(other.blocks), "another chunk has another floor");
    }

    private static void fill(TestBlocks blocks, String filler) {
        DeepFillColumns.fill(
            blocks,
            1,
            -3,
            MIN_Y,
            TOP_Y,
            UndergroundSettings.BedrockFloor.VANILLA,
            false,
            BEDROCK,
            filler,
            STONE
        );
    }

    /** Every column filled with a block from {@code y = 0} to {@code y = 63}. */
    private static TestBlocks terrain(String block) {
        TestBlocks blocks = new TestBlocks();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 64; y++) {
                    blocks.set(x, y, z, block);
                }
            }
        }

        return blocks;
    }

    private static final class TestBlocks implements DeepFillColumns.Blocks<String> {
        private final Map<Long, String> blocks = new HashMap<>();

        @Override
        public String get(int x, int y, int z) {
            return this.blocks.getOrDefault(key(x, y, z), AIR);
        }

        @Override
        public void set(int x, int y, int z, String block) {
            this.blocks.put(key(x, y, z), block);
        }

        @Override
        public boolean isAir(String block) {
            return block.equals(AIR);
        }

        @Override
        public boolean isBedrock(String block) {
            return block.equals(BEDROCK);
        }

        @Override
        public boolean isSolid(String block) {
            return !block.equals(AIR) && !block.equals(WATER);
        }

        private static long key(int x, int y, int z) {
            return ((long) y << 8) | (x << 4) | z;
        }
    }
}
