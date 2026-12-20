package sayys.ccapi.platform.density;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ClassicSurfaceTest {
    private static final int COLUMNS = 5;
    private static final int LAYERS = 33;
    private static final int CELL_HEIGHT = 8;
    private static final int CELL_WIDTH = 4;

    /** A height map whose density falls by one per block up and rises by one per block east: zero at 60.5 + x. */
    private static double[] slope() {
        double[] heightMap = new double[COLUMNS * COLUMNS * LAYERS];

        for (int cornerX = 0; cornerX < COLUMNS; cornerX++) {
            for (int cornerZ = 0; cornerZ < COLUMNS; cornerZ++) {
                for (int layer = 0; layer < LAYERS; layer++) {
                    heightMap[(cornerX * COLUMNS + cornerZ) * LAYERS + layer] = 60.5
                        + cornerX * CELL_WIDTH
                        - layer * CELL_HEIGHT;
                }
            }
        }

        return heightMap;
    }

    @Test
    void interpolatesEveryColumnBetweenTheCorners() {
        int[] tops = ClassicSurface.topStones(slope());

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                assertEquals(60 + x, tops[x * 16 + z], "column " + x + " " + z);
            }
        }
    }

    @Test
    void averagesTheSurfaceOfEachQuartColumn() {
        float[] surfaces = ClassicSurface.quartSurfaces(ClassicSurface.topStones(slope()));

        for (int quartX = 0; quartX < 4; quartX++) {
            for (int quartZ = 0; quartZ < 4; quartZ++) {
                assertEquals(62.5F + quartX * CELL_WIDTH, surfaces[quartX * 4 + quartZ]);
            }
        }
    }

    @Test
    void findsNoStoneWhereTheDensityStaysNegative() {
        double[] heightMap = new double[COLUMNS * COLUMNS * LAYERS];
        Arrays.fill(heightMap, -1.0);
        int[] none = new int[256];
        Arrays.fill(none, -1);

        assertArrayEquals(none, ClassicSurface.topStones(heightMap));
    }
}
