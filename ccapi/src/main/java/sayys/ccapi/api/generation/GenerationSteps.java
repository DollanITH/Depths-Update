package sayys.ccapi.api.generation;

import net.minecraft.world.chunk.ChunkPrimer;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.platform.generation.ChunkDepthFill;
import sayys.ccapi.platform.generation.ChunkSteps;
import sayys.ccapi.platform.generation.GenerationMarks;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;
import sayys.ccapi.platform.registry.PrimerProcessorRegistry;
import sayys.ccapi.platform.registry.Registries;

/**
 * Steps of extended generation that a chunk generator can call on its own buffer, at the moments it chooses. Otherwise
 * Caves &amp; Cliffs API runs them after generation.
 *
 * <p>A generator can call them unconditionally: each step runs once per buffer, and does nothing where it does not
 * apply.</p>
 *
 * <pre>{@code
 * ChunkPrimer primer = new ChunkPrimer();
 * PrimerContext context = new PrimerContext(world, chunkX, chunkZ, CCAPI.getHeightInfo(world), biomes);
 *
 * buildTerrain(primer);                              // the generator's own terrain, from y = 0 up
 * GenerationSteps.fillDepth(context, primer);        // the policy's fill below y = 0
 * buildSurface(primer);
 * GenerationSteps.placeFloor(context, primer);       // the policy's bedrock floor at the bottom
 * GenerationSteps.underground(context, primer);      // strata, noise caves, aquifers, modern carvers
 * runCarvers(primer);                                // the generator's own caves, after the underground
 * }</pre>
 */
@Experimental
public final class GenerationSteps {
    private GenerationSteps() {}

    /**
     * Fills every column with terrain near {@code y = 0} down to the bottom of the world, as configured
     * ({@code height/depth_fill}, {@code height/depth_fill_block}). Keeps every block the generator placed and places
     * no floor. Call it after the terrain and before the surface.
     *
     * @param context the chunk
     * @param primer the buffer
     */
    public static void fillDepth(PrimerContext context, ChunkPrimer primer) {
        ChunkDepthFill.fillDepth(context.world(), context.chunkX(), context.chunkZ(), primer);
    }

    /**
     * Places the configured bedrock floor ({@code bedrock/floor_layers}, {@code bedrock/flat}) at the bottom of
     * the world, in every column that has a block there.
     *
     * @param context the chunk
     * @param primer the buffer
     */
    public static void placeFloor(PrimerContext context, ChunkPrimer primer) {
        ChunkDepthFill.placeFloor(context.world(), context.chunkX(), context.chunkZ(), primer);
    }

    /**
     * Runs the registered primer processors: strata such as deepslate and ore veins, then noise caves, aquifers and
     * modern carvers. Call it after the surface and before the generator's own carvers.
     *
     * <p>Where the world is not extended below {@code y = 0}, only processors registered for
     * {@link PrimerProcessors.Height#EVERY_HEIGHT} run.</p>
     *
     * @param context the chunk
     * @param primer the buffer
     */
    public static void underground(PrimerContext context, ChunkPrimer primer) {
        if (!ChunkDepthFill.generatesUnderground(context.world())) {
            return;
        }

        boolean marks = EngineRequirements.isAvailable(EngineFeature.GENERATION_MARKS);

        if (ChunkSteps.calledUnderground(
            marks,
            GeneratorProfiles.of(context.world()).runsUnderground(),
            GenerationMarks.of(primer)
        )) {
            underground(Registries.PRIMER_PROCESSORS, context, primer, ChunkDepthFill.isDeep(context.world()));
        }
    }

    /** The step for a world that generates its underground; apart so that it runs without a game's configuration. */
    static void underground(
        PrimerProcessorRegistry processors,
        PrimerContext context,
        ChunkPrimer primer,
        boolean deep
    ) {
        if (GenerationMarks.has(primer, GenerationMarks.UNDERGROUND)) {
            return;
        }

        processors.run(context, primer, deep);

        GenerationMarks.add(primer, GenerationMarks.UNDERGROUND);
    }
}
