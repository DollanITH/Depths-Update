package sayys.ccapi.api.generation;

import net.minecraft.world.chunk.ChunkPrimer;

/**
 * Works on the blocks of a new chunk after its terrain and surface are built, before decoration.
 *
 * <p>The primer takes absolute Y coordinates over the whole world height. For vanilla's Overworld generator, processors
 * run before its cave and ravine carvers; for other generators, after the generator returns its chunk.</p>
 *
 * @see PrimerProcessors
 */
@FunctionalInterface
public interface PrimerProcessor {
    /**
     * Processes a chunk.
     *
     * @param context the chunk
     * @param primer its blocks, with absolute Y coordinates
     */
    void process(PrimerContext context, ChunkPrimer primer);
}
