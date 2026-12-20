package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightLayout;

class HeightResolverTest {
    private static final HeightLayout MODERN = HeightLayout.of(-64, 384);
    private static final HeightLayout DEEP = HeightLayout.of(-128, 384);

    @Test
    void storedLayoutsWinAndReportTheIgnoredRequest() {
        HeightResolver.Resolution resolution = HeightResolver.resolve(MODERN, DEEP, HeightLayout.VANILLA);

        assertEquals(MODERN, resolution.layout());
        assertEquals(HeightResolver.Source.STORED, resolution.source());
        assertEquals(DEEP, resolution.ignored());
        assertFalse(resolution.shouldLock());
    }

    @Test
    void storedLayoutsMatchingTheRequestIgnoreNothing() {
        assertNull(HeightResolver.resolve(MODERN, MODERN, HeightLayout.VANILLA).ignored());
    }

    @Test
    void configuredLayoutsAreLocked() {
        HeightResolver.Resolution resolution = HeightResolver.resolve(null, MODERN, HeightLayout.VANILLA);

        assertEquals(MODERN, resolution.layout());
        assertEquals(HeightResolver.Source.CONFIG, resolution.source());
        assertTrue(resolution.shouldLock());
    }

    @Test
    void theVanillaFallbackIsNeverLocked() {
        HeightResolver.Resolution resolution = HeightResolver.resolve(null, null, HeightLayout.VANILLA_NETHER);

        assertEquals(HeightLayout.VANILLA_NETHER, resolution.layout());
        assertEquals(HeightResolver.Source.FALLBACK, resolution.source());
        assertFalse(resolution.shouldLock());
    }
}
