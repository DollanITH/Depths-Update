package sayys.ccapi.platform.biome;

import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Per-block 3D biomes captured with a section that a renderer copies for meshing off the main thread.
 */
public interface SectionBiomeSnapshot {
    /**
     * Returns the biomes of the section's blocks, indexed {@code y << 8 | z << 4 | x}.
     *
     * @return the biomes, or {@code null} without 3D biomes
     */
    Biome @Nullable [] ccapi$blockBiomes();
}
