package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class WritableAreaTest {
    @Test
    void populationKeepsOffTheOuterColumnsOfItsFourChunks() {
        WritableArea area = WritableArea.ofPopulation(2, -1);

        assertTrue(area.contains(new BlockPos(33, -64, -15)));
        assertTrue(area.contains(new BlockPos(62, 300, 14)));
        assertFalse(area.contains(new BlockPos(32, 0, 0)), "outermost column of the populated chunk");
        assertFalse(area.contains(new BlockPos(63, 0, 0)), "outermost column of the +X neighbour");
        assertFalse(area.contains(new BlockPos(40, 0, -17)), "the -Z neighbour");
    }

    @Test
    void featuresAtTheirPositionsCanReachEightBlocks() {
        WritableArea area = WritableArea.ofPopulation(0, 0);

        // 1.12.2 population places features from x + 8 to x + 23 of the populated chunk.
        assertEquals(7, area.distanceToEdge(new BlockPos(8, 0, 20)));
        assertEquals(7, area.distanceToEdge(new BlockPos(23, 0, 15)));
        assertEquals(-1, area.distanceToEdge(new BlockPos(0, 0, 15)));
        assertThrows(IllegalArgumentException.class, () -> new WritableArea(5, 0, 4, 0));
    }
}
