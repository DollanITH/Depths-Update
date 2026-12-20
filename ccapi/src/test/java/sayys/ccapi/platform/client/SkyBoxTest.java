package sayys.ccapi.platform.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SkyBoxTest {
    @Test
    void unextendedWorldsKeepTheVanillaBox() {
        assertEquals(65.0, SkyBox.heightConstant(65.0, null));
    }
}
