package sayys.ccapi.api.height;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.util.BlockSpec;
import sayys.ccapi.core.DepthFillConfigParser;

class DepthFillTest {
    @Test
    void entriesParseModesAndFillers() {
        DepthFillConfigParser.Result result = DepthFillConfigParser.parse(
            new String[]{"0=EXTEND", " 7 = extend , minecraft:netherrack ", "-1=NONE", "3=EXTEND,minecraft:stone:2"}
        );

        assertTrue(result.errors().isEmpty());
        assertSame(DepthFill.EXTEND, result.fills().get(0));
        assertSame(DepthFill.NONE, result.fills().get(-1));
        assertEquals(new BlockSpec("minecraft:netherrack", BlockSpec.NO_META), result.fills().get(7).filler());
        assertEquals(new BlockSpec("minecraft:stone", 2), result.fills().get(3).filler());
        assertNull(result.fills().get(0).filler());
    }

    @Test
    void malformedEntriesAreReportedAndSkipped() {
        DepthFillConfigParser.Result result = DepthFillConfigParser.parse(
            new String[]{"0", "x=EXTEND", "1=FILL", "2=NONE,minecraft:stone", "4=EXTEND"}
        );

        assertEquals(4, result.errors().size());
        assertEquals(1, result.fills().size());
        assertTrue(result.fills().containsKey(4));
    }

    @Test
    void noneTakesNoFiller() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new DepthFill(DepthFill.Mode.NONE, new BlockSpec("minecraft:stone", BlockSpec.NO_META))
        );
    }

    @Test
    void emptyColumnsAreNotExtended() {
        assertFalse(DepthFill.columnHasTerrain(y -> false));
        assertFalse(DepthFill.columnHasTerrain(y -> y >= DepthFill.TERRAIN_PROBE_HEIGHT));
    }

    @Test
    void columnsWithTerrainNearZeroAreExtended() {
        assertTrue(DepthFill.columnHasTerrain(y -> y == 0));
        // The vanilla bedrock floor is filtered, leaving 0..4 empty under the stone.
        assertTrue(DepthFill.columnHasTerrain(y -> y >= 5));
    }
}
