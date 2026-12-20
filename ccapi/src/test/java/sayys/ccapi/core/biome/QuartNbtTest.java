package sayys.ccapi.core.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

class QuartNbtTest {
    private static final Set<String> KNOWN = Set.of("plains", "hell", "sky");
    private static final Function<String, String> LOOKUP = name -> KNOWN.contains(name) ? name : null;

    private static QuartContainer<String> filled(Function<Integer, String> valueOf) {
        QuartContainer<String> section = new QuartContainer<>();

        for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
            section.set(cell, valueOf.apply(cell));
        }

        return section;
    }

    @Test
    void sectionsSurviveARoundTrip() {
        QuartContainer<String> section = filled(cell -> cell < 32 ? "hell" : "plains");
        NBTTagCompound entry = QuartNbt.write(-4, section, Function.identity());
        QuartContainer<String> read = new QuartContainer<>();

        QuartNbt.read(entry, read, LOOKUP, name -> {});

        assertEquals(-4, QuartNbt.sectionY(entry));
        assertTrue(entry.hasKey("Data"));

        for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
            assertEquals(section.get(cell), read.get(cell));
        }
    }

    @Test
    void singleValueSectionsSaveOnlyTheirPalette() {
        NBTTagCompound entry = QuartNbt.write(17, filled(cell -> "sky"), Function.identity());
        QuartContainer<String> read = new QuartContainer<>();

        QuartNbt.read(entry, read, LOOKUP, name -> {});

        assertFalse(entry.hasKey("Data"));
        assertTrue(read.isComplete());
        assertEquals("sky", read.get(3, 3, 3));
    }

    @Test
    void incompleteSectionsAreNotSaved() {
        QuartContainer<String> section = new QuartContainer<>();
        section.set(0, "plains");

        assertNull(QuartNbt.write(0, section, Function.identity()));
    }

    @Test
    void unknownNamesLeaveTheirCellsUnset() {
        NBTTagCompound entry = QuartNbt.write(
            0,
            filled(cell -> cell == 0 ? "removed_biome" : "plains"),
            Function.identity()
        );
        QuartContainer<String> read = new QuartContainer<>();
        List<String> unknown = new ArrayList<>();

        QuartNbt.read(entry, read, LOOKUP, unknown::add);

        assertEquals(List.of("removed_biome"), unknown);
        assertNull(read.get(0));
        assertEquals("plains", read.get(1));
    }
}
