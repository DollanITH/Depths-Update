package sayys.ccapi.api.underground;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class VanillaFeatureTest {
    @Test
    void featureKeysAreLowerCamelCase() {
        assertEquals("lavaLakes", VanillaFeature.LAVA_LAKES.key());
        assertEquals("caves", VanillaFeature.CAVES.key());
        assertEquals(Optional.of(VanillaFeature.DIAMOND_ORE), VanillaFeature.byKey("diamondOre"));
        assertEquals(Optional.empty(), VanillaFeature.byKey("DIAMOND_ORE"));

        for (VanillaFeature feature : VanillaFeature.values()) {
            assertEquals(Optional.of(feature), VanillaFeature.byKey(feature.key()));
        }
    }
}
