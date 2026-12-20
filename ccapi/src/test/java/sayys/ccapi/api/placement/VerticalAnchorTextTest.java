package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Random;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.Heights;

class VerticalAnchorTextTest {
    private static final HeightInfo MODERN = new HeightInfo() {
        @Override
        public int minY() {
            return -64;
        }

        @Override
        public int height() {
            return 384;
        }

        @Override
        public int voidDamageLevel() {
            return -128;
        }

        @Override
        public boolean isExtended() {
            return true;
        }

        @Override
        public boolean isInBounds(int y) {
            return y >= minY() && y <= maxY();
        }
    };

    @Test
    void parsesEveryForm() {
        assertEquals(VerticalAnchor.absolute(-64), VerticalAnchor.parse("-64"));
        assertEquals(VerticalAnchor.absolute(12), VerticalAnchor.parse("+12"));
        assertEquals(VerticalAnchor.aboveBottom(0), VerticalAnchor.parse("bottom"));
        assertEquals(VerticalAnchor.aboveBottom(8), VerticalAnchor.parse("Bottom + 8"));
        assertEquals(VerticalAnchor.belowTop(10), VerticalAnchor.parse("top-10"));
        assertEquals(VerticalAnchor.belowTop(-2), VerticalAnchor.parse("top+2"));
        assertEquals(VerticalAnchor.relativeToSeaLevel(-20), VerticalAnchor.parse(" sea - 20 "));
        assertEquals(VerticalAnchor.seaLevel(), VerticalAnchor.parse("SEA"));
    }

    @Test
    void formatsWhatItParses() {
        for (String text : new String[]{
            "-64",
            "0",
            "bottom",
            "bottom+8",
            "bottom-3",
            "top",
            "top-10",
            "top+2",
            "sea",
            "sea+4",
            "sea-20"}) {
            assertEquals(text, VerticalAnchor.parse(text).format(), text);
        }
    }

    @Test
    void refusesOtherText() {
        for (String text : new String[]{"", "bottom8", "seabed", "top+-2", "middle", "1.5"}) {
            assertThrows(IllegalArgumentException.class, () -> VerticalAnchor.parse(text), text);
        }
    }

    @Test
    void resolvesWithAHeightAndASeaLevel() {
        assertEquals(-56, VerticalAnchor.parse("bottom+8").resolveY(MODERN, 63));
        assertEquals(309, VerticalAnchor.parse("top-10").resolveY(MODERN, 63));
        assertEquals(67, VerticalAnchor.parse("sea+4").resolveY(MODERN, 63));
        assertEquals(16, VerticalAnchor.parse("16").resolveY(MODERN, 63));
    }

    @Test
    void heightHelpersCoverTheWholeWorld() {
        assertEquals(320, MODERN.topY());
        assertEquals(-64, MODERN.clamp(-100));
        assertEquals(319, MODERN.clamp(400));
        assertEquals(30, MODERN.clamp(30));

        Random rand = new Random(1L);
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for (int i = 0; i < 20000; i++) {
            int y = Heights.randomY(rand, MODERN);
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }

        assertEquals(-64, lowest);
        assertEquals(319, highest);
    }
}
