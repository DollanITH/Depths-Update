package sayys.ccapi.api.biome;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.height.QuartPos;

/**
 * Source of biomes at quart resolution (4x4x4 blocks).
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.biome.BiomeResolver}, with
 * {@link Biome} in place of {@code Holder<Biome>}.</p>
 */
@FunctionalInterface
public interface BiomeResolver {
    /** Returns the biome of a quart. */
    Biome getNoiseBiome(int quartX, int quartY, int quartZ);

    /**
     * Collects the biomes of all quarts within a cube around a block position.
     *
     * @param x the block X coordinate of the center
     * @param y the block Y coordinate of the center
     * @param z the block Z coordinate of the center
     * @param radius the half edge length of the cube in blocks
     * @return the distinct biomes
     */
    default Set<Biome> getBiomesWithin(int x, int y, int z, int radius) {
        int minQuartX = QuartPos.fromBlock(x - radius);
        int minQuartY = QuartPos.fromBlock(y - radius);
        int minQuartZ = QuartPos.fromBlock(z - radius);
        int maxQuartX = QuartPos.fromBlock(x + radius);
        int maxQuartY = QuartPos.fromBlock(y + radius);
        int maxQuartZ = QuartPos.fromBlock(z + radius);
        Set<Biome> biomes = new HashSet<>();

        for (int noiseZ = minQuartZ; noiseZ <= maxQuartZ; noiseZ++) {
            for (int noiseX = minQuartX; noiseX <= maxQuartX; noiseX++) {
                for (int noiseY = minQuartY; noiseY <= maxQuartY; noiseY++) {
                    biomes.add(this.getNoiseBiome(noiseX, noiseY, noiseZ));
                }
            }
        }

        return biomes;
    }
}
