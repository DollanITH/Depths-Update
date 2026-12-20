package sayys.ccapi.platform.generation;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;

/**
 * Marks the steps of extended generation that already ran on a generation buffer, and on the chunk built from it, so
 * that each runs once whether the generator or Caves &amp; Cliffs API runs it. Implemented on {@link ChunkPrimer} and
 * {@link Chunk} by Mixins of the {@code generation} module; without them, {@link #of} answers {@code 0}.
 */
public interface GenerationMarks {
    /** The fill below {@code y = 0}. */
    int DEPTH_FILL = 1;

    /** The bedrock floor at the bottom of the world. */
    int FLOOR = 1 << 1;

    /** The primer processors: strata, noise caves, aquifers and modern carvers. */
    int UNDERGROUND = 1 << 2;

    /**
     * Returns the steps that ran.
     *
     * @return the steps, as a combination of the constants of this interface
     */
    int ccapi$generationMarks();

    /**
     * Adds steps that ran.
     *
     * @param marks the steps
     */
    void ccapi$addGenerationMarks(int marks);

    /**
     * Returns the steps that ran on a buffer or chunk.
     *
     * @param target the buffer or chunk
     * @return the steps, {@code 0} where the Mixins are not applied
     */
    static int of(Object target) {
        return target instanceof GenerationMarks marks ? marks.ccapi$generationMarks() : 0;
    }

    /**
     * Tests whether a step ran on a buffer or chunk.
     *
     * @param target the buffer or chunk
     * @param mark the step
     * @return {@code true} if it ran
     */
    static boolean has(Object target, int mark) {
        return target instanceof GenerationMarks marks && (marks.ccapi$generationMarks() & mark) == mark;
    }

    /**
     * Records that a step ran on a buffer or chunk; nothing where the Mixins are not applied.
     *
     * @param target the buffer or chunk
     * @param mark the step
     */
    static void add(Object target, int mark) {
        if (target instanceof GenerationMarks marks) {
            marks.ccapi$addGenerationMarks(mark);
        }
    }
}
