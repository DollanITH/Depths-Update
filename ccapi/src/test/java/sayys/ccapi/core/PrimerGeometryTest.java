package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightLayout;

class PrimerGeometryTest {
    @Test
    void vanillaMatchesTheVanillaPrimer() {
        assertEquals(8, PrimerGeometry.VANILLA.yBits());
        assertEquals(65536, PrimerGeometry.VANILLA.arraySize());
        // Vanilla ChunkPrimer#getBlockIndex: x << 12 | z << 8 | y
        assertEquals(5 << 12 | 9 << 8 | 70, PrimerGeometry.VANILLA.index(5, 70, 9));
    }

    @Test
    void indicesAreDistinctAndInsideTheBuffer() {
        PrimerGeometry geometry = new PrimerGeometry(-64, 320);
        Set<Integer> seen = new HashSet<>();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = geometry.minY(); y < geometry.maxY(); y++) {
                    int index = geometry.index(x, y, z);

                    assertTrue(index >= 0 && index < geometry.arraySize());
                    assertTrue(seen.add(index));
                }
            }
        }
    }

    @Test
    void geometryCoversTheUnionOfLayouts() {
        // A deep and a tall dimension: the largest single layout would not hold the other one.
        PrimerGeometry geometry = PrimerGeometry.VANILLA.including(HeightLayout.of(-256, 512))
            .including(HeightLayout.of(0, 512));

        assertEquals(-256, geometry.minY());
        assertEquals(512, geometry.maxY());
        assertTrue(geometry.covers(HeightLayout.of(-256, 512)));
        assertTrue(geometry.covers(HeightLayout.of(0, 512)));
        assertFalse(PrimerGeometry.VANILLA.covers(HeightLayout.of(-64, 384)));
        assertTrue(geometry.arraySize() >= 16 * 16 * 768);
    }

    @Test
    void geometryAlwaysHoldsTheVanillaRange() {
        assertThrows(IllegalArgumentException.class, () -> new PrimerGeometry(16, 256));
        assertThrows(IllegalArgumentException.class, () -> new PrimerGeometry(0, 240));
    }
}
