package sayys.ccapi.api.height;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CoordinatesTest {
    @Test
    void sectionsRoundTowardsNegativeInfinity() {
        assertEquals(-4, SectionPos.blockToSectionCoord(-64));
        assertEquals(-1, SectionPos.blockToSectionCoord(-1));
        assertEquals(19, SectionPos.blockToSectionCoord(319));
        assertEquals(-64, SectionPos.sectionToBlockCoord(-4));
        assertEquals(15, SectionPos.sectionRelative(-1));
    }

    @Test
    void quartsAreFourBlocks() {
        assertEquals(-1, QuartPos.fromBlock(-1));
        assertEquals(-16, QuartPos.fromBlock(-64));
        assertEquals(-64, QuartPos.toBlock(-16));
        assertEquals(-16, QuartPos.fromSection(-4));
        assertEquals(-4, QuartPos.toSection(-16));
    }
}
