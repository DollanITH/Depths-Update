package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightLayout;

class HeightRequestTest {
    @Test
    void registeredLayoutsKeepTheirRangeAndLogicalHeight() {
        HeightRequest request = HeightRequest.of(new HeightLayout(-64, 320, 192), -128);

        assertEquals(new HeightRequest(-64, 256, OptionalInt.of(192), -128), request);
        assertEquals(new HeightLayout(-64, 320, 192), request.layoutFor(HeightLayout.VANILLA_NETHER));
    }

    @Test
    void configurationWinsOverRegistrations() {
        HeightRequest configured = new HeightRequest(-128, 256, OptionalInt.empty(), -128);

        Map<Integer, HeightRequest> combined = HeightRequest.combine(
            Map.of(0, HeightLayout.MODERN_OVERWORLD, 7, HeightLayout.MODERN_OVERWORLD),
            Map.of(0, configured),
            -128
        );

        assertEquals(configured, combined.get(0));
        assertEquals(HeightRequest.of(HeightLayout.MODERN_OVERWORLD, -128), combined.get(7));
        assertEquals(2, combined.size());
    }
}
