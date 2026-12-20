package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

class HeightConfigParserTest {
    private static HeightConfigParser.Result parse(String... entries) {
        return HeightConfigParser.parse(entries, -128);
    }

    @Test
    void shortEntriesUseTheDefaultLevels() {
        HeightConfigParser.Result result = parse("-1:-64:256");
        HeightRequest nether = result.requests().get(-1);

        assertEquals(-64, nether.minY());
        assertEquals(256, nether.topY());
        assertEquals(-128, nether.voidDamageLevel());
        assertEquals(OptionalInt.empty(), nether.logicalHeight());
        assertTrue(result.lavaLevels().isEmpty());
        assertTrue(result.warnings().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void longEntriesSetTheirOwnLevels() {
        HeightConfigParser.Result result = parse(" 0 : -64 : 320 : -40 : -100 ");
        HeightRequest overworld = result.requests().get(0);

        assertEquals(Map.of(0, -40), result.lavaLevels());
        assertEquals(1, result.warnings().size());
        assertEquals(-100, overworld.voidDamageLevel());
    }

    @Test
    void sixthFieldSetsTheLogicalHeight() {
        HeightRequest nether = parse("-1:-64:256:-54:-128:160").requests().get(-1);

        assertEquals(OptionalInt.of(160), nether.logicalHeight());
    }

    @Test
    void boundsAreRoundedOutwardsWithAWarning() {
        HeightConfigParser.Result result = parse("7:-60:300");
        HeightRequest request = result.requests().get(7);

        assertEquals(-64, request.minY());
        assertEquals(304, request.topY());
        assertEquals(2, result.warnings().size());
    }

    @Test
    void malformedEntriesAreReportedAndSkipped() {
        HeightConfigParser.Result result = parse(
            "1:2",
            "x:0:256",
            "3:64:64",
            "4:-512:512",
            "5:-64:320:1",
            "6:0:256",
            "8:64:320",
            "9:-64:320:-54:-128:400"
        );

        assertEquals(7, result.errors().size());
        assertEquals(1, result.requests().size());
        assertTrue(result.requests().containsKey(6));
    }

    @Test
    void roundingNeverMakesTheWorldShallower() {
        List<String> warnings = new ArrayList<>();

        assertEquals(-16, HeightConfigParser.roundToSection(-1, false, "a", warnings));
        assertEquals(0, HeightConfigParser.roundToSection(-1, true, "b", warnings));
        assertEquals(272, HeightConfigParser.roundToSection(257, true, "c", warnings));
        assertEquals(256, HeightConfigParser.roundToSection(256, true, "d", warnings));
        assertEquals(3, warnings.size());
    }
}
