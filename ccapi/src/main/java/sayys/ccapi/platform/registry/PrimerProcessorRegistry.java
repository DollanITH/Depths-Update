package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.generation.PrimerProcessor;
import sayys.ccapi.api.generation.PrimerProcessors;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.platform.generation.ChunkSteps;

/** The primer processors behind {@link PrimerProcessors}, run in phase order and, within a phase, in registration order. */
public final class PrimerProcessorRegistry extends Registry {
    private final List<PrimerProcessors.Entry> entries = new ArrayList<>();
    private volatile List<PrimerProcessors.Entry> ordered = List.of();

    /** Creates an empty, open registry. */
    public PrimerProcessorRegistry() {
        super("Primer processors have to be registered before a server loads its worlds");
    }

    /**
     * Registers a processor, and the policy key that switches it.
     *
     * @param id its id
     * @param phase the phase to run it in
     * @param dimensions the dimensions it runs in
     * @param height the heights it runs at
     * @param processor the processor
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a processor of the same id is registered
     */
    public synchronized void register(
        ResourceLocation id,
        PrimerProcessors.Phase phase,
        Dimensions dimensions,
        PrimerProcessors.Height height,
        PrimerProcessor processor
    ) {
        PrimerProcessors.Entry entry = new PrimerProcessors.Entry(
            id,
            phase,
            dimensions,
            height,
            processor,
            PolicyKeys.processorEnabled(id)
        );
        checkOpen();

        if (this.entries.stream().anyMatch(existing -> existing.id().equals(id))) {
            throw new IllegalArgumentException("Primer processor " + id + " is already registered");
        }

        PolicyKeys.register(entry.key());
        this.entries.add(entry);
        // The sort is stable: within a phase, processors keep their registration order.
        this.ordered = this.entries.stream().sorted(Comparator.comparing(PrimerProcessors.Entry::phase)).toList();
    }

    /**
     * Returns the processors, in the order they run.
     *
     * @return the processors
     */
    public List<PrimerProcessors.Entry> registered() {
        return this.ordered;
    }

    /**
     * Tests whether the processors are due on a chunk: all of them, or those registered for every height if one runs
     * in the world; without one, nothing is built for them.
     *
     * @param processors which processors the chunk's steps ask for
     * @param world the world
     * @return {@code true} if {@link #run} is to be called
     */
    public boolean isDue(ChunkSteps.Processors processors, World world) {
        return processors == ChunkSteps.Processors.ALL
            || processors == ChunkSteps.Processors.EVERY_HEIGHT && anyEveryHeight(world);
    }

    /**
     * Runs the processors that apply to a chunk, in phase order: those registered for its world and switched on in
     * its policy.
     *
     * @param context the chunk
     * @param primer its blocks, with absolute Y coordinates
     * @param extended {@code true} for a chunk of a dimension extended below {@code y = 0}, whose depths are generated
     *     or filled: every processor of the world runs. {@code false} for any other chunk: only processors registered
     *     for every height run.
     */
    public void run(PrimerContext context, ChunkPrimer primer, boolean extended) {
        World world = context.world();
        UndergroundPolicy policy = null;

        for (PrimerProcessors.Entry entry : this.ordered) {
            if ((extended || entry.height() == PrimerProcessors.Height.EVERY_HEIGHT)
                && entry.dimensions().contains(world)) {
                if (policy == null) {
                    policy = CCAPI.getPolicy(world);
                }

                if (policy.get(entry.key())) {
                    entry.processor().process(context, primer);
                }
            }
        }
    }

    /**
     * Tests whether any processor registered for every height applies to a world.
     *
     * @param world the world
     * @return {@code true} if one does
     */
    public boolean anyEveryHeight(World world) {
        UndergroundPolicy policy = null;

        for (PrimerProcessors.Entry entry : this.ordered) {
            if (entry.height() == PrimerProcessors.Height.EVERY_HEIGHT && entry.dimensions().contains(world)) {
                if (policy == null) {
                    policy = CCAPI.getPolicy(world);
                }

                if (policy.get(entry.key())) {
                    return true;
                }
            }
        }

        return false;
    }
}
