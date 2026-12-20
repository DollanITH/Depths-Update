package sayys.ccapi.platform.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import net.minecraft.init.Biomes;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.BiomeSet;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.Climate.Parameter;
import sayys.ccapi.api.biome.Climate.ParameterPoint;
import sayys.ccapi.api.policy.PolicyKey;

class CaveBiomeRegistryTest {
    /** A dimension of this test's own, since registering enables 3D biomes for it. */
    private static final int DIMENSION = 4077;
    private static final Parameter FULL = CaveBiomes.FULL_RANGE;
    private static final ParameterPoint ANYWHERE = CaveBiomes.underground(FULL, FULL, FULL, FULL, FULL);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void aSurfaceConditionIsTheDefaultOfASettingThatReadsAsItPrints() {
        CaveBiomeRegistry registry = new CaveBiomeRegistry();
        registry.register(DIMENSION, Biomes.ICE_PLAINS, ANYWHERE, Optional.of(BiomeSet.ofTypeNames("SNOWY")));
        PolicyKey<Optional<BiomeSet>> key = registry.surfaceBiomesKey(Biomes.ICE_PLAINS);

        assertEquals("ccapi:cave_biomes/minecraft/ice_flats/surface_biomes", key.id().toString());
        assertEquals("#SNOWY", key.type().print(key.defaultValue()));
        assertEquals(key.defaultValue(), key.type().parse("#snowy"));
        assertEquals("minecraft:desert, #SNOWY", key.type().print(key.type().parse("minecraft:desert,#SNOWY")));
        assertEquals(Optional.empty(), key.type().parse(" "));
        assertEquals(1, registry.registered(DIMENSION).size());
    }

    @Test
    void withoutAConditionTheSettingIsEmpty() {
        CaveBiomeRegistry registry = new CaveBiomeRegistry();
        registry.register(DIMENSION, Biomes.DESERT, ANYWHERE);

        assertTrue(registry.surfaceBiomesKey(Biomes.DESERT).defaultValue().isEmpty());
        assertNull(registry.surfaceBiomesKey(Biomes.PLAINS));
    }

    @Test
    void severalPointsShareOneCondition() {
        CaveBiomeRegistry registry = new CaveBiomeRegistry();
        registry.register(DIMENSION, Biomes.FOREST, ANYWHERE, Optional.of(BiomeSet.ofTypeNames("FOREST")));
        registry.register(DIMENSION, Biomes.FOREST, ANYWHERE, Optional.of(BiomeSet.ofTypeNames("FOREST")));

        assertEquals(2, registry.registered(DIMENSION).size());
        assertThrows(IllegalArgumentException.class, () -> registry.register(DIMENSION, Biomes.FOREST, ANYWHERE));
        assertThrows(
            IllegalArgumentException.class,
            () -> registry.register(DIMENSION, Biomes.FOREST, ANYWHERE, Optional.of(BiomeSet.ofTypeNames("SNOWY")))
        );
        assertEquals(2, registry.registered(DIMENSION).size());
    }

    @Test
    void aClosedRegistryRefuses() {
        CaveBiomeRegistry registry = new CaveBiomeRegistry();
        registry.close();

        assertThrows(IllegalStateException.class, () -> registry.register(DIMENSION, Biomes.SWAMPLAND, ANYWHERE));
    }
}
