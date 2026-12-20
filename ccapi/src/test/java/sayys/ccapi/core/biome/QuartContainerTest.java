package sayys.ccapi.core.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class QuartContainerTest {
    @Test
    void cellsFollowModernOrder() {
        assertEquals(0, QuartContainer.index(0, 0, 0));
        assertEquals(1, QuartContainer.index(1, 0, 0));
        assertEquals(4, QuartContainer.index(0, 0, 1));
        assertEquals(16, QuartContainer.index(0, 1, 0));
        assertEquals(63, QuartContainer.index(3, 3, 3));
    }

    @Test
    void cellsStartUnsetAndKeepTheirValues() {
        QuartContainer<String> container = new QuartContainer<>();

        assertNull(container.get(1, 2, 3));
        assertFalse(container.isComplete());

        for (int index = 0; index < QuartContainer.SIZE; index++) {
            container.set(index, index % 2 == 0 ? "plains" : "hell");
        }

        assertTrue(container.isComplete());
        assertEquals("plains", container.get(0, 0, 0));
        assertEquals("hell", container.get(1, 0, 0));
        assertEquals(List.of("plains", "hell"), container.compactPalette());
    }

    @Test
    void overwritingManyValuesKeepsTheLatest() {
        QuartContainer<Integer> container = new QuartContainer<>();

        for (int round = 0; round < 10; round++) {
            for (int index = 0; index < QuartContainer.SIZE; index++) {
                container.set(index, round * QuartContainer.SIZE + index);
            }
        }

        for (int index = 0; index < QuartContainer.SIZE; index++) {
            assertEquals(9 * QuartContainer.SIZE + index, container.get(index));
        }
    }
}
