package sayys.ccapi.api.height;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

import sayys.ccapi.core.HeightRequest;
import sayys.ccapi.core.Layouts;

class HeightLayoutTest {
    private static HeightRequest request(int minY, int maxY) {
        return new HeightRequest(minY, maxY, OptionalInt.empty(), -128);
    }

    @Test
    void layoutsAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new HeightLayout(-60, 384, 380));
        assertThrows(IllegalArgumentException.class, () -> new HeightLayout(0, 250, 250));
        assertThrows(IllegalArgumentException.class, () -> new HeightLayout(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new HeightLayout(0, 256, 257));
        assertThrows(IllegalArgumentException.class, () -> new HeightLayout(0, 256, -1));
    }

    @Test
    void coverageComparesBlockRanges() {
        assertTrue(HeightLayout.of(-64, 384).covers(HeightLayout.VANILLA));
        assertFalse(HeightLayout.VANILLA.covers(HeightLayout.of(-64, 384)));
        assertTrue(HeightLayout.VANILLA.covers(HeightLayout.VANILLA_NETHER));
    }

    @Test
    void fullHeightDimensionsUseTheWholeRequestedHeight() {
        HeightLayout overworld = request(-64, 320).layoutFor(HeightLayout.VANILLA);

        assertEquals(384, overworld.logicalHeight());
        assertEquals(320, Layouts.logicalTopY(overworld));
    }

    @Test
    void theNetherKeepsItsLogicalTop() {
        HeightLayout extendedDown = request(-64, 256).layoutFor(HeightLayout.VANILLA_NETHER);
        HeightLayout extendedUp = request(0, 384).layoutFor(HeightLayout.VANILLA_NETHER);

        assertEquals(128, Layouts.logicalTopY(extendedDown));
        assertEquals(192, extendedDown.logicalHeight());
        assertEquals(128, Layouts.logicalTopY(extendedUp));
    }

    @Test
    void anExplicitLogicalHeightWins() {
        HeightRequest request = new HeightRequest(-64, 256, OptionalInt.of(64), -128);

        assertEquals(0, Layouts.logicalTopY(request.layoutFor(HeightLayout.VANILLA_NETHER)));
    }

    @Test
    void requestsAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> request(64, 320));
        assertThrows(IllegalArgumentException.class, () -> request(-512, 512));
        assertThrows(IllegalArgumentException.class, () -> new HeightRequest(-64, 320, OptionalInt.of(500), -128));
    }

    @Test
    void maxYIsTheHighestBlockLikeModernVanilla() {
        assertEquals(255, HeightLayout.VANILLA.maxY());
        assertEquals(-64, HeightLayout.MODERN_OVERWORLD.minY());
        assertEquals(319, HeightLayout.MODERN_OVERWORLD.maxY());
        assertEquals(384, HeightLayout.MODERN_OVERWORLD.height());
        assertEquals(HeightLayout.MODERN_OVERWORLD, HeightLayout.of(-64, 384));
    }

    @Test
    void layoutsConvertToAndFromExclusiveTops() {
        assertEquals(320, Layouts.topY(HeightLayout.MODERN_OVERWORLD));
        assertEquals(HeightLayout.MODERN_OVERWORLD, Layouts.fromTop(-64, 320));
        assertEquals(new HeightLayout(-64, 320, 192), Layouts.fromTop(-64, 256, 192));
    }
}
