package sayys.ccapi.api.generation;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of {@link PrimerProcessor}s, run in phase order and, within a phase, in registration order.
 *
 * <p>Register processors during mod loading, at the latest in post-initialization. The {@link Height} says whether one
 * runs only where a dimension extends below {@code y = 0} or at every height. Each can be switched off in the policy
 * ({@link PolicyKeys#processorEnabled}).</p>
 *
 * <pre>{@code
 * PrimerProcessors.register(new ResourceLocation("examplemod", "strata"), PrimerProcessors.Phase.STRATA,
 *     Dimensions.of(0), PrimerProcessors.Height.EXTENDED_ONLY, (context, primer) -> { ... });
 * }</pre>
 */
public final class PrimerProcessors {
    /** The order processors run in. */
    public enum Phase {
        /** Replaces stone with other stone types, such as deepslate layers. */
        STRATA,
        /** Carves caves into the finished stone. */
        CARVERS
    }

    /** The heights a processor runs at. */
    public enum Height {
        /** Only in dimensions extended below {@code y = 0}, whose depths are generated or filled. */
        EXTENDED_ONLY,
        /** Also in dimensions of vanilla height, and in those whose depths are left empty. */
        EVERY_HEIGHT
    }

    private PrimerProcessors() {}

    /**
     * A registered processor.
     *
     * @param id the id, also used in the policy
     * @param phase the phase it runs in
     * @param dimensions the dimensions it runs in
     * @param height the heights it runs at
     * @param key the policy key that switches it
     */
    public record Entry(
        ResourceLocation id,
        Phase phase,
        Dimensions dimensions,
        Height height,
        PrimerProcessor processor,
        PolicyKey<Boolean> key
    ) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(phase, "phase");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(height, "height");
            Objects.requireNonNull(processor, "processor");
            Objects.requireNonNull(key, "key");
        }

        /** Returns the mod that registered the processor: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a processor, and the policy key that switches it.
     *
     * @param id the id, unique among registered processors
     * @param phase the phase to run it in
     * @param dimensions the dimensions it runs in
     * @param height the heights it runs at
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(
        ResourceLocation id,
        Phase phase,
        Dimensions dimensions,
        Height height,
        PrimerProcessor processor
    ) {
        Registries.PRIMER_PROCESSORS.register(id, phase, dimensions, height, processor);
    }

    /** Returns the registered processors, in the order they run: by phase, within a phase by registration. */
    public static List<Entry> registered() {
        return Registries.PRIMER_PROCESSORS.registered();
    }
}
