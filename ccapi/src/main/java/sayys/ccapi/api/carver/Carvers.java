package sayys.ccapi.api.carver;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.placement.FeatureScope;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of modern vanilla's kind of carvers. They run apart from 1.12.2's cave and ravine carvers, so a dimension
 * can use either kind, both or neither.
 *
 * <p>Register carvers during mod loading, at the latest in post-initialization. The biome in a carver's scope is the
 * surface biome of the start chunk. A carver's seed depends on its position in the registry, as modern vanilla's
 * depends on the position in the biome's list. Bedrock and the top 7 blocks of the world are never carved.</p>
 *
 * <p>Each carver gets the policy keys {@code enabled}, {@code probability}, {@code min_y} and {@code max_y} under
 * {@code ccapi:carvers/<namespace>/<path>/}.</p>
 *
 * <pre>{@code
 * Carvers.register(new ResourceLocation("examplemod", "cave"), new CaveCarver(CaveCarver.Settings.CAVE),
 *     FeatureScope.dimensions(0));
 * }</pre>
 */
public final class Carvers {
    private Carvers() {}

    /**
     * A registered carver.
     *
     * @param id the id, also used in the policy
     * @param scope the dimensions and the biomes of start chunks
     * @param index the carver's position in the registry, part of its seed
     */
    public record Entry(ResourceLocation id, Carver carver, FeatureScope scope, int index) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(carver, "carver");
            Objects.requireNonNull(scope, "scope");
        }

        /** Returns the mod that registered it: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a carver.
     *
     * @param id the id, unique among registered carvers
     * @param scope the dimensions and the biomes of start chunks
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, Carver carver, FeatureScope scope) {
        Registries.CARVERS.register(id, carver, scope);
    }

    /** Returns the registered carvers in the order of registration. */
    public static List<Entry> registered() {
        return Registries.CARVERS.registered();
    }
}
