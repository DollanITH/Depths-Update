package sayys.ccapi.platform.biome;

import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.core.biome.QuartContainer;

/**
 * Quart biome storage attached to every chunk by the biomes module.
 */
public interface ChunkBiomeHolder {
    /**
     * Returns the quart biome containers of the chunk, one per section in height order
     * ({@code sectionY - minSection}).
     *
     * @return the containers, or {@code null} if the chunk's world does not use 3D biomes
     */
    QuartContainer<Biome> @Nullable [] ccapi$biomeSections();
}
