package sayys.ccapi.platform.generation;

import net.minecraft.world.chunk.ChunkPrimer;

/**
 * The highest Y written to a generation buffer, so that scans from the top of the world can start below the air that
 * was never written. Implemented on {@link ChunkPrimer} by a Mixin of the {@code generation} module, which sees every
 * {@code setBlockState} of the class itself; subclasses may override it, so they are not trusted.
 */
public interface PrimerTop {
    /**
     * Returns the highest Y written so far.
     *
     * @return the Y, or {@link Integer#MIN_VALUE} if nothing was written
     */
    int ccapi$highestWrittenY();

    /**
     * Returns the highest Y a scan of a buffer from the top has to start at: its highest written Y where it is known,
     * otherwise the given top.
     *
     * @param primer the buffer
     * @param maxY the highest Y of the world
     * @return the Y to start at
     */
    static int scanStart(ChunkPrimer primer, int maxY) {
        if (primer.getClass() == ChunkPrimer.class && primer instanceof PrimerTop top) {
            return Math.min(maxY, top.ccapi$highestWrittenY());
        }

        return maxY;
    }
}
