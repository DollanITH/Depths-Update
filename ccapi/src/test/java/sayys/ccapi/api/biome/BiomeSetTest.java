package sayys.ccapi.api.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class BiomeSetTest {
    @Test
    void parseReadsWhatToStringPrints() {
        BiomeSet set = BiomeSet.parse(" minecraft:ice_flats ,#snowy");

        assertEquals("minecraft:ice_flats, #SNOWY", set.toString());
        assertEquals(set, BiomeSet.parse(set.toString().replace("#SNOWY", "#snowy")));
    }

    @Test
    void typeNamesIgnoreCase() {
        assertEquals(BiomeSet.ofTypeNames("SNOWY"), BiomeSet.ofTypeNames("snowy"));
    }

    @Test
    void parseRefusesEmptyNames() {
        assertThrows(IllegalArgumentException.class, () -> BiomeSet.parse(""));
        assertThrows(IllegalArgumentException.class, () -> BiomeSet.parse("minecraft:desert,,#SANDY"));
    }
}
