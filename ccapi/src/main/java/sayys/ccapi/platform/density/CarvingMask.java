package sayys.ccapi.platform.density;

import java.util.BitSet;

import sayys.ccapi.api.carver.CarverOutput;
import sayys.ccapi.core.ChunkColumns;

/** The blocks of a chunk that carvers marked, as modern vanilla's {@code CarvingMask}. */
final class CarvingMask implements CarverOutput {
    private final int minY;
    private final int maxY;
    private final int height;
    private final BitSet marked;

    CarvingMask(int minY, int maxY) {
        this.minY = minY;
        this.maxY = maxY;
        this.height = Math.max(maxY - minY + 1, 0);
        this.marked = new BitSet(ChunkColumns.COUNT * this.height);
    }

    private int index(int x, int y, int z) {
        return ChunkColumns.index(x, z) * this.height + y - this.minY;
    }

    @Override
    public void carve(int x, int y, int z) {
        this.marked.set(this.index(x, y, z));
    }

    boolean isCarved(int x, int y, int z) {
        return this.marked.get(this.index(x, y, z));
    }

    boolean isEmpty() {
        return this.marked.isEmpty();
    }

    @Override
    public int minY() {
        return this.minY;
    }

    @Override
    public int maxY() {
        return this.maxY;
    }
}
