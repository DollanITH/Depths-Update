package sayys.ccapi.api.generation;

import java.util.Objects;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.height.HeightInfo;

/**
 * The chunk a {@link PrimerProcessor} works on.
 *
 * @param world the world the chunk belongs to
 * @param height the height of the world
 * @param biomes the biomes of the chunk's columns, indexed {@code z << 4 | x}
 */
public record PrimerContext(World world, int chunkX, int chunkZ, HeightInfo height, Biome[] biomes) {
    public PrimerContext {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(height, "height");
        Objects.requireNonNull(biomes, "biomes");
    }
}
