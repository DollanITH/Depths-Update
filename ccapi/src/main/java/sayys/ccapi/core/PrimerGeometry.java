package sayys.ccapi.core;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;

/**
 * Shape of every {@code ChunkPrimer}: one buffer layout shared by all dimensions, because primers
 * are created without knowing their world.
 *
 * <p>The vertical range is the union of every layout in use, so each dimension's blocks fit. Index
 * layout: {@code x << (yBits + 4) | z << yBits | (y - minY)}.</p>
 *
 * @param minY the lowest Y coordinate a primer holds
 * @param maxY the exclusive top Y coordinate a primer holds
 */
public record PrimerGeometry(int minY, int maxY) {
    /** Vanilla primer: {@code 0..255}, 65536 entries. */
    public static final PrimerGeometry VANILLA = new PrimerGeometry(0, 256);

    private static final int MAX_SPAN = 4096;

    public PrimerGeometry {
        if (minY > 0 || maxY < HeightLayout.VANILLA.height() || maxY - minY > MAX_SPAN) {
            throw new IllegalArgumentException(
                "Primer range " + minY + ".." + maxY + " must contain 0..255 and span at most " + MAX_SPAN + " blocks"
            );
        }
    }

    /** Number of bits addressing Y. */
    public int yBits() {
        return Integer.SIZE - Integer.numberOfLeadingZeros(this.maxY - this.minY - 1);
    }

    /** Number of entries of a primer buffer. */
    public int arraySize() {
        return ChunkColumns.COUNT << this.yBits();
    }

    /**
     * Returns the buffer index of a block.
     *
     * @param x the local X coordinate in {@code [0, 15]}
     * @param y the block Y coordinate
     * @param z the local Z coordinate in {@code [0, 15]}
     * @return the index
     */
    public int index(int x, int y, int z) {
        int yBits = this.yBits();

        return x << (yBits + SectionPos.SECTION_BITS) | z << yBits | (y - this.minY);
    }

    /**
     * Returns the geometry holding both this range and a layout.
     *
     * @param layout the layout
     * @return the enclosing geometry
     */
    public PrimerGeometry including(HeightLayout layout) {
        return new PrimerGeometry(Math.min(this.minY, layout.minY()), Math.max(this.maxY, Layouts.topY(layout)));
    }

    /** Tests whether every block of a layout fits. */
    public boolean covers(HeightLayout layout) {
        return this.minY <= layout.minY() && this.maxY >= Layouts.topY(layout);
    }
}
