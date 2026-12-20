package sayys.ccapi.core.biome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.QuartPos;

/**
 * Values of the 4x4x4 quarts of one section, stored with a palette.
 *
 * <p>Cells are ordered like modern vanilla biome containers: {@code index = y << 4 | z << 2 | x}.
 * Cells start unset and read as {@code null}.</p>
 *
 * @param <T> the value type
 */
public final class QuartContainer<T> {
    /** Number of quarts per section edge. */
    public static final int EDGE = QuartPos.SECTION_SIZE;
    /** Number of cells. */
    public static final int SIZE = EDGE * EDGE * EDGE;

    private static final byte UNSET = -1;

    private final List<T> palette;
    private final byte[] cells;

    /** Creates an empty container. */
    public QuartContainer() {
        this.palette = new ArrayList<>();
        this.cells = new byte[SIZE];
        Arrays.fill(this.cells, UNSET);
    }

    /**
     * Returns the cell index of local quart coordinates.
     *
     * @param x the local quart X coordinate in {@code [0, 3]}
     * @param y the local quart Y coordinate in {@code [0, 3]}
     * @param z the local quart Z coordinate in {@code [0, 3]}
     * @return the index in {@code [0, 63]}
     */
    public static int index(int x, int y, int z) {
        return y << 4 | z << 2 | x;
    }

    /**
     * Returns the value of a cell.
     *
     * @param x the local quart X coordinate in {@code [0, 3]}
     * @param y the local quart Y coordinate in {@code [0, 3]}
     * @param z the local quart Z coordinate in {@code [0, 3]}
     * @return the value, or {@code null} if unset
     */
    public @Nullable T get(int x, int y, int z) {
        return this.get(index(x, y, z));
    }

    /**
     * Returns the value of a cell.
     *
     * @param index the cell index
     * @return the value, or {@code null} if unset
     */
    public @Nullable T get(int index) {
        byte paletteIndex = this.cells[index];

        return paletteIndex == UNSET ? null : this.palette.get(paletteIndex);
    }

    /**
     * Sets the value of a cell.
     *
     * @param x the local quart X coordinate in {@code [0, 3]}
     * @param y the local quart Y coordinate in {@code [0, 3]}
     * @param z the local quart Z coordinate in {@code [0, 3]}
     * @param value the value
     */
    public void set(int x, int y, int z, T value) {
        this.set(index(x, y, z), value);
    }

    /**
     * Sets the value of a cell.
     *
     * @param index the cell index
     * @param value the value
     */
    public void set(int index, T value) {
        Objects.requireNonNull(value, "value");
        int paletteIndex = this.palette.indexOf(value);

        if (paletteIndex < 0) {
            if (this.palette.size() == Byte.MAX_VALUE) {
                this.compact();
            }

            paletteIndex = this.palette.size();
            this.palette.add(value);
        }

        this.cells[index] = (byte) paletteIndex;
    }

    /**
     * Drops palette entries no cell uses. The palette only grows while cells are overwritten, and a byte holds
     * at most {@value Byte#MAX_VALUE} indices, while a section never uses more than {@value #SIZE} values.
     */
    private void compact() {
        List<T> live = this.compactPalette();

        for (int index = 0; index < SIZE; index++) {
            if (this.cells[index] != UNSET) {
                this.cells[index] = (byte) live.indexOf(this.palette.get(this.cells[index]));
            }
        }

        this.palette.clear();
        this.palette.addAll(live);
    }

    /**
     * Tests whether every cell is set.
     *
     * @return {@code true} if complete
     */
    public boolean isComplete() {
        for (byte cell : this.cells) {
            if (cell == UNSET) {
                return false;
            }
        }

        return true;
    }

    /**
     * Returns the distinct values of all set cells, in order of first occurrence by cell index.
     *
     * @return the compacted palette
     */
    public List<T> compactPalette() {
        List<T> compact = new ArrayList<>();

        for (int index = 0; index < SIZE; index++) {
            T value = this.get(index);

            if (value != null && !compact.contains(value)) {
                compact.add(value);
            }
        }

        return compact;
    }
}
