package sayys.ccapi.core.biome;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants;
import org.jspecify.annotations.Nullable;

/**
 * NBT form of a section's quarts: a palette of names and one palette index per cell, by name as modern
 * vanilla saves biomes, so that saved data survives changes of numeric ids. As in 26.4, a section of a single
 * value saves only its palette.
 */
public final class QuartNbt {
    private static final String KEY_Y = "Y";
    private static final String KEY_PALETTE = "Palette";
    private static final String KEY_DATA = "Data";

    private QuartNbt() {}

    /**
     * Writes a section.
     *
     * @param sectionY the section Y coordinate
     * @param section the section
     * @param name the saved name of a value
     * @param <T> the value type
     * @return the section tag, or {@code null} if the section is not completely set
     */
    public static <T> @Nullable NBTTagCompound write(
        int sectionY,
        QuartContainer<T> section,
        Function<T, String> name
    ) {
        if (!section.isComplete()) {
            return null;
        }

        List<T> palette = section.compactPalette();
        NBTTagList names = new NBTTagList();
        palette.forEach(value -> names.appendTag(new NBTTagString(name.apply(value))));

        NBTTagCompound entry = new NBTTagCompound();
        entry.setByte(KEY_Y, (byte) sectionY);
        entry.setTag(KEY_PALETTE, names);

        if (palette.size() > 1) {
            byte[] data = new byte[QuartContainer.SIZE];

            for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
                data[cell] = (byte) palette.indexOf(section.get(cell));
            }

            entry.setByteArray(KEY_DATA, data);
        }

        return entry;
    }

    /**
     * Returns the section Y coordinate of a section tag.
     *
     * @param entry the section tag
     * @return the section Y coordinate
     */
    public static int sectionY(NBTTagCompound entry) {
        return entry.getByte(KEY_Y);
    }

    /**
     * Reads a section into a container. Cells whose name is unknown, or whose data is invalid, stay unset.
     *
     * @param entry the section tag
     * @param section the container
     * @param lookup finds the value of a saved name, {@code null} if unknown
     * @param unknown receives every unknown name
     * @param <T> the value type
     */
    public static <T> void read(
        NBTTagCompound entry,
        QuartContainer<T> section,
        Function<String, @Nullable T> lookup,
        Consumer<String> unknown
    ) {
        NBTTagList names = entry.getTagList(KEY_PALETTE, Constants.NBT.TAG_STRING);
        Object[] palette = new Object[names.tagCount()];

        for (int i = 0; i < palette.length; i++) {
            palette[i] = lookup.apply(names.getStringTagAt(i));

            if (palette[i] == null) {
                unknown.accept(names.getStringTagAt(i));
            }
        }

        byte[] data = entry.hasKey(KEY_DATA, Constants.NBT.TAG_BYTE_ARRAY) ? entry.getByteArray(KEY_DATA) : null;

        if (data == null && palette.length != 1 || data != null && data.length != QuartContainer.SIZE) {
            return;
        }

        for (int cell = 0; cell < QuartContainer.SIZE; cell++) {
            int paletteIndex = data == null ? 0 : data[cell];

            if (paletteIndex >= 0 && paletteIndex < palette.length && palette[paletteIndex] != null) {
                @SuppressWarnings("unchecked")
                T value = (T) palette[paletteIndex];

                section.set(cell, value);
            }
        }
    }
}
