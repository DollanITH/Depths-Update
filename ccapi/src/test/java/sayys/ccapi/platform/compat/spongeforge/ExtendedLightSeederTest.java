package sayys.ccapi.platform.compat.spongeforge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

class ExtendedLightSeederTest {
    @Test
    void keepsPropagationInsideTheSourceChunkWithoutLookingItUp() {
        Object source = new Object();

        Object selected = ExtendedLightSeeder.chunkAtBlock(
            0,
            0,
            15,
            15,
            source,
            (chunkX, chunkZ) -> fail("source chunk should not be looked up")
        );

        assertSame(source, selected);
    }

    @Test
    void resolvesLoadedChunksAcrossPositiveAndNegativeBorders() {
        Object east = new Object();
        Object west = new Object();

        Object selectedEast = ExtendedLightSeeder.chunkAtBlock(
            0,
            0,
            16,
            15,
            new Object(),
            (chunkX, chunkZ) -> {
                assertEquals(1, chunkX);
                assertEquals(0, chunkZ);
                return east;
            }
        );
        Object selectedWest = ExtendedLightSeeder.chunkAtBlock(
            0,
            0,
            -1,
            0,
            new Object(),
            (chunkX, chunkZ) -> {
                assertEquals(-1, chunkX);
                assertEquals(0, chunkZ);
                return west;
            }
        );

        assertSame(east, selectedEast);
        assertSame(west, selectedWest);
    }

    @Test
    void skipsBoundaryWhenAdjacentChunkIsNotLoaded() {
        Object selected = ExtendedLightSeeder.chunkAtBlock(
            0,
            0,
            16,
            0,
            new Object(),
            (chunkX, chunkZ) -> null
        );

        assertNull(selected);
    }
}
