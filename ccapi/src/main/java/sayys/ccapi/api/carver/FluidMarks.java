package sayys.ccapi.api.carver;

import java.util.Arrays;

import sayys.ccapi.core.ChunkColumns;

/**
 * The fluid that {@link CarvingGuard}s mark in a chunk, per column as one range from its lowest to its highest marked
 * block. Carvers treat a marked block as water: they carve nothing beside it nor in the three blocks below it.
 */
public final class FluidMarks {
    private final int[] low = new int[256];
    private final int[] high = new int[256];
    private boolean any;

    /** Starts without marks. */
    public FluidMarks() {
        Arrays.fill(this.low, Integer.MAX_VALUE);
        Arrays.fill(this.high, Integer.MIN_VALUE);
    }

    /**
     * Marks fluid in a column of the chunk. Several ranges in one column merge into the range that spans them.
     *
     * @param x the column's X coordinate in the chunk, 0 to 15
     * @param z the column's Z coordinate in the chunk, 0 to 15
     * @param minY the lowest Y of the fluid
     * @param maxY the highest Y of the fluid
     */
    public void mark(int x, int z, int minY, int maxY) {
        if (x < 0 || x > 15 || z < 0 || z > 15) {
            throw new IllegalArgumentException("Column " + x + ", " + z + " is not in the chunk");
        }

        if (minY > maxY) {
            return;
        }

        int column = ChunkColumns.index(x, z);
        this.low[column] = Math.min(this.low[column], minY);
        this.high[column] = Math.max(this.high[column], maxY);
        this.any = true;
    }

    /**
     * Tests whether nothing is marked.
     *
     * @return {@code true} if no column has a mark
     */
    public boolean isEmpty() {
        return !this.any;
    }

    /**
     * Returns the lowest marked Y of a column.
     *
     * @param column the column, indexed {@code z << 4 | x}
     * @return the Y, or {@link Integer#MAX_VALUE} if the column has no mark
     */
    public int low(int column) {
        return this.low[column];
    }

    /**
     * Returns the highest marked Y of a column.
     *
     * @param column the column, indexed {@code z << 4 | x}
     * @return the Y, or {@link Integer#MIN_VALUE} if the column has no mark
     */
    public int high(int column) {
        return this.high[column];
    }
}
