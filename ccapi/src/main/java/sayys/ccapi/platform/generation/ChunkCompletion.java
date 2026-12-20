package sayys.ccapi.platform.generation;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.core.BedrockFilter;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.biome.ColumnBiomes;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.registry.Registries;
import sayys.ccapi.platform.world.ChunkPrimerAdapter;

/**
 * Completes the chunks of generators from outside, around the call that generates a chunk: drops the bedrock the
 * policy replaces while the generator runs, then fills the finished chunk below {@code y = 0} and runs the primer
 * processors on it, as {@link ChunkSteps} decides. Called by the Mixin of that call.
 */
public final class ChunkCompletion {
    private ChunkCompletion() {}

    /**
     * Starts dropping the bedrock the policy replaces, before the generator generates a chunk.
     *
     * @param facts the facts of the world and its generator
     * @return what is dropped, to give {@link #endGenerating}
     */
    public static ChunkSteps.Filter beginGenerating(ChunkFacts facts) {
        ChunkSteps.Filter filter = ChunkSteps.whileGenerating(facts);

        if (filter.any()) {
            BedrockFilter.begin(filter.floor(), filter.ceiling());
        }

        return filter;
    }

    /**
     * Stops dropping bedrock, once the generator has returned or failed.
     *
     * @param filter what {@link #beginGenerating} returned
     */
    public static void endGenerating(ChunkSteps.Filter filter) {
        if (filter.any()) {
            BedrockFilter.end();
        }
    }

    /**
     * Completes a chunk its generator has returned: fills it below {@code y = 0} and runs the primer processors on
     * it, where those steps are still due.
     *
     * @param world the server world
     * @param x the chunk X coordinate
     * @param z the chunk Z coordinate
     * @param chunk the chunk
     * @param facts the facts of the world and its generator, gathered before the chunk generated
     */
    public static void afterGenerating(World world, int x, int z, Chunk chunk, ChunkFacts facts) {
        ChunkSteps.After after = ChunkSteps.afterGenerating(facts, GenerationMarks.of(chunk));
        boolean processors = Registries.PRIMER_PROCESSORS.isDue(after.processors(), world);

        if (!after.fill() && !processors && !after.relight()) {
            return;
        }

        HeightContext height = HeightManager.get(world);
        ChunkPrimerAdapter blocks = new ChunkPrimerAdapter(chunk, height);

        // The steps that ran on the generator's buffer apply to the chunk built from it.
        GenerationMarks.add(blocks, GenerationMarks.of(chunk));

        if (after.fill()) {
            ChunkDepthFill.fill(world, x, z, blocks, facts);
        }

        if (processors) {
            Registries.PRIMER_PROCESSORS.run(
                new PrimerContext(world, x, z, height, ColumnBiomes.getAll(chunk)),
                blocks,
                after.processors() == ChunkSteps.Processors.ALL
            );
        }

        chunk.generateSkylightMap();
    }
}
