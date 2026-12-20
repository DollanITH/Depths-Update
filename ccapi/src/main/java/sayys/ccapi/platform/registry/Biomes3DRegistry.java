package sayys.ccapi.platform.registry;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.Biomes3D;

/** The dimensions with 3D biomes and their biome sources, behind {@link Biomes3D}. */
public final class Biomes3DRegistry extends Registry {
    private final Set<Integer> enabled = ConcurrentHashMap.newKeySet();
    private final Map<Integer, Function<World, BiomeSource>> sources = new ConcurrentHashMap<>();

    /** Creates an empty, open registry. */
    public Biomes3DRegistry() {
        super("3D biomes have to be enabled before a server loads its worlds");
    }

    /**
     * Enables 3D biomes in a dimension.
     *
     * @param dimensionId the dimension
     * @throws IllegalStateException if the registry is closed
     */
    public void enable(int dimensionId) {
        checkOpen();
        this.enabled.add(dimensionId);
    }

    /**
     * Registers the biome source of a dimension and enables 3D biomes in it.
     *
     * @param dimensionId the dimension
     * @param factory creates the source for a world
     * @throws IllegalStateException if the registry is closed
     */
    public void registerSource(int dimensionId, Function<World, BiomeSource> factory) {
        Objects.requireNonNull(factory, "factory");
        checkOpen();
        this.sources.put(dimensionId, factory);
        this.enabled.add(dimensionId);
    }

    /**
     * Returns the dimensions with 3D biomes.
     *
     * @return the dimension ids
     */
    public Set<Integer> registeredDimensions() {
        return Set.copyOf(this.enabled);
    }

    /**
     * Returns the biome source registered for a dimension.
     *
     * @param dimensionId the dimension
     * @return the factory, or {@code null}
     */
    public @Nullable Function<World, BiomeSource> registeredSource(int dimensionId) {
        return this.sources.get(dimensionId);
    }
}
