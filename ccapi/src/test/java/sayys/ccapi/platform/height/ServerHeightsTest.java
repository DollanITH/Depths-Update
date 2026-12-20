package sayys.ccapi.platform.height;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.core.HeightResolver;

/** Tests which resolutions of {@link ServerHeights} lock a dimension's vanilla layout. */
class ServerHeightsTest {
    private static final HeightLayout VANILLA = HeightLayout.VANILLA;
    private static final HeightLayout EXTENDED = new HeightLayout(-64, 384, 384);

    private static HeightResolver.Resolution resolve(HeightLayout stored, HeightLayout configured) {
        return HeightResolver.resolve(stored, configured, VANILLA);
    }

    @Test
    void aNewDimensionWithoutARequestLocksItsVanillaLayoutWithOrWithoutTheModule() {
        assertTrue(ServerHeights.locksVanilla(resolve(null, null), VANILLA, false, true));
        assertTrue(ServerHeights.locksVanilla(resolve(null, null), VANILLA, false, false));
    }

    @Test
    void aRequestIgnoredForADisabledModuleLocksTheVanillaLayout() {
        assertTrue(ServerHeights.locksVanilla(resolve(null, EXTENDED), VANILLA, false, false));
    }

    @Test
    void aRequestIgnoredForSwitchedOffMixinsLocksNothing() {
        assertFalse(ServerHeights.locksVanilla(resolve(null, EXTENDED), VANILLA, false, true));
    }

    @Test
    void aDimensionWithSavedChunksOrALockIsNotLockedAgain() {
        assertFalse(ServerHeights.locksVanilla(resolve(null, null), VANILLA, true, false));
        assertFalse(ServerHeights.locksVanilla(resolve(null, EXTENDED), VANILLA, true, false));
        assertFalse(ServerHeights.locksVanilla(resolve(VANILLA, EXTENDED), VANILLA, false, false));
        assertFalse(ServerHeights.locksVanilla(resolve(VANILLA, null), VANILLA, false, true));
    }
}
