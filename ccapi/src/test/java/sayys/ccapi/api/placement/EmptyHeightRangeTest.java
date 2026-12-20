package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EmptyHeightRangeTest {
    private static final HeightProvider DEEP = HeightProvider.uniform(
        VerticalAnchor.aboveBottom(6),
        VerticalAnchor.absolute(-1)
    );
    private static final WorldGenerationContext VANILLA = new WorldGenerationContext(0, 256, 63);
    private static final WorldGenerationContext EXTENDED = new WorldGenerationContext(-64, 384, 63);

    @Test
    void aRangeBelowZeroIsEmptyAtVanillaHeight() {
        assertTrue(DEEP.isEmpty(VANILLA));
        assertFalse(DEEP.isEmpty(EXTENDED));
        assertTrue(
            HeightProvider.veryBiasedToBottom(VerticalAnchor.bottom(), VerticalAnchor.absolute(-8), 8).isEmpty(VANILLA)
        );
        assertFalse(HeightProvider.constant(VerticalAnchor.absolute(-30)).isEmpty(VANILLA), "constants have no range");
    }
}
