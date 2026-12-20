package sayys.ccapi.api.biome;

import java.util.Set;
import java.util.function.Function;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.registry.Registries;

/**
 * Entry point for three-dimensional biomes.
 *
 * <p>Dimensions keep vanilla's 2D biomes unless a mod, during mod loading, or the configuration enables 3D biomes for
 * them. They then take their biomes from a registered {@link BiomeSource}, or from a {@link LegacyBiomeSource} over
 * their 1.12.2 biome provider. A dimension that has used 3D biomes in a world keeps them in that world.</p>
 *
 * <pre>{@code
 * Biomes3D.registerSource(0, world -> new MyBiomeSource(new LegacyBiomeSource(world.getBiomeProvider())));
 * }</pre>
 */
public final class Biomes3D {
    private Biomes3D() {}

    /**
     * Enables 3D biomes for a dimension, with the source registered for it or a {@link LegacyBiomeSource}.
     *
     * @throws IllegalStateException if a server has already started loading
     */
    public static void enable(int dimensionId) {
        Registries.BIOMES_3D.enable(dimensionId);
    }

    /**
     * Registers the biome source of a dimension and enables 3D biomes for it. A later registration for the
     * same dimension replaces an earlier one.
     *
     * @param factory creates the source for a world of the dimension
     * @throws IllegalStateException if a server has already started loading
     */
    public static void registerSource(int dimensionId, Function<World, BiomeSource> factory) {
        Registries.BIOMES_3D.registerSource(dimensionId, factory);
    }

    /**
     * Returns the dimensions mods enabled 3D biomes for.
     *
     * @return the dimension ids
     */
    public static Set<Integer> registeredDimensions() {
        return Registries.BIOMES_3D.registeredDimensions();
    }

    /**
     * Returns the source factory registered for a dimension.
     *
     * @return the factory, or {@code null} for a {@link LegacyBiomeSource}
     */
    public static @Nullable Function<World, BiomeSource> registeredSource(int dimensionId) {
        return Registries.BIOMES_3D.registeredSource(dimensionId);
    }

    /**
     * Tests whether a world uses 3D biomes.
     *
     * @return {@code true} if its biomes vary with height
     */
    public static boolean isEnabled(World world) {
        return WorldBiomes.isEnabled(world);
    }

    /** Returns the stored biome of a quart, without the per-block zoom of {@code World#getBiome}. */
    public static Biome getNoiseBiome(World world, int quartX, int quartY, int quartZ) {
        return WorldBiomes.getNoiseBiome(world, quartX, quartY, quartZ);
    }

    /**
     * Returns the biome at the surface of a column. Generators should decorate a chunk with this biome:
     * {@code World#getBiome} at {@code y = 0}, which 1.12.2's generators use, may be a cave biome.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the biome, the 2D biome of the column in worlds without 3D biomes
     */
    public static Biome getSurfaceBiome(World world, int x, int z) {
        return WorldBiomes.getSurfaceBiome(world, x, z);
    }
}
