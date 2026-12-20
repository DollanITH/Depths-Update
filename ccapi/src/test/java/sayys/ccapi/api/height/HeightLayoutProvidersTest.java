package sayys.ccapi.api.height;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import sayys.ccapi.platform.registry.HeightLayoutProviderRegistry;

class HeightLayoutProvidersTest {
    private static final HeightLayoutProvider DEEP = request -> Optional.of(HeightLayout.of(-128, 512));
    private static final HeightLayoutProvider NONE = request -> Optional.empty();

    /** JUnit creates the test class anew for each test, so each test has a registry of its own. */
    private final HeightLayoutProviderRegistry providers = new HeightLayoutProviderRegistry();

    @Test
    void providersAreFoundByWorldTypeWhateverItsCase() {
        this.providers.register("OTG", DEEP, "otg");

        assertSame(DEEP, this.providers.of("otg").orElseThrow());
        assertEquals(Optional.of("otg"), this.providers.registrant("Otg"));
        assertTrue(this.providers.of("default").isEmpty());
    }

    @Test
    void firstProviderOfAWorldTypeWins() {
        this.providers.register("rtgc", DEEP, "rtgc");
        this.providers.register("RTGC", NONE, "addon");

        assertSame(DEEP, this.providers.of("rtgc").orElseThrow());
    }

    @Test
    void providersSupportEveryLayoutByDefault() {
        HeightLayoutRequest request = new HeightLayoutRequest(
            0,
            "OTG",
            "world",
            "",
            new File("."),
            HeightLayout.VANILLA
        );

        assertTrue(DEEP.supports(HeightLayout.of(-256, 512), request));
        assertEquals(Optional.of(HeightLayout.of(-128, 512)), DEEP.layout(request));
    }

    @Test
    void registrationClosesBeforeServersLoad() {
        this.providers.close();

        assertThrows(IllegalStateException.class, () -> this.providers.register("OTG", DEEP, "late"));
    }
}
