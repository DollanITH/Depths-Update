package sayys.ccapi.platform.density;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.chunk.ChunkPrimer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.carver.FluidMarks;

/** Fluid that guards mark keeps carvers clear of it as the chunk's own water does. */
class CarvingGuardTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void marksCountAsWater() {
        FluidMarks marks = new FluidMarks();
        marks.mark(5, 6, -40, -36);
        WaterColumns water = WaterColumns.withMarks(null, marks);

        assertTrue(water.contains(5, -38, 6));
        assertFalse(water.contains(5, -35, 6));
        assertFalse(water.isSafe(6, -38, 6), "beside the mark");
        assertFalse(water.isSafe(5, -42, 6), "under the mark");
        assertTrue(water.isSafe(5, -46, 6), "far under the mark");
        assertTrue(water.isSafe(9, -38, 6), "away from the mark");
    }

    @Test
    void marksWidenTheChunksOwnWater() {
        ChunkPrimer primer = new ChunkPrimer();
        primer.setBlockState(2, 60, 3, Blocks.WATER.getDefaultState());
        FluidMarks marks = new FluidMarks();
        marks.mark(2, 3, 20, 25);
        marks.mark(2, 3, 30, 31);
        WaterColumns water = WaterColumns.withMarks(WaterColumns.scan(primer, 0, 255), marks);

        assertTrue(water.contains(2, 20, 3));
        assertTrue(water.contains(2, 45, 3), "one range per column spans both");
        assertTrue(water.contains(2, 60, 3));
        assertFalse(water.contains(2, 61, 3));
    }

    @Test
    void withoutMarksTheWaterStays() {
        ChunkPrimer primer = new ChunkPrimer();
        primer.setBlockState(2, 60, 3, Blocks.WATER.getDefaultState());
        WaterColumns scanned = WaterColumns.scan(primer, 0, 255);

        assertSame(scanned, WaterColumns.withMarks(scanned, new FluidMarks()));
        assertNull(WaterColumns.withMarks(null, new FluidMarks()));
    }

    @Test
    void marksStayInTheChunk() {
        FluidMarks marks = new FluidMarks();

        assertThrows(IllegalArgumentException.class, () -> marks.mark(16, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> marks.mark(0, -1, 0, 1));
        marks.mark(0, 0, 5, 4);
        assertTrue(marks.isEmpty(), "an empty range marks nothing");
    }
}
