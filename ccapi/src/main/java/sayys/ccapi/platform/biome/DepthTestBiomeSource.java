package sayys.ccapi.platform.biome;

import java.util.stream.Stream;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.height.QuartPos;

/**
 * Diagnostic source: Hell below {@code y = 0}, Sky above {@code y = 255}, the wrapped source in between.
 * Makes 3D biomes visible in F3 and in grass and water colours without biome content.
 */
public final class DepthTestBiomeSource extends BiomeSource {
    private static final int BELOW_QUART_Y = QuartPos.fromBlock(0);
    private static final int ABOVE_QUART_Y = QuartPos.fromBlock(256);

    private final BiomeSource wrapped;

    /**
     * Creates the source.
     *
     * @param wrapped the source of the biomes between {@code y = 0} and {@code y = 255}
     */
    public DepthTestBiomeSource(BiomeSource wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    protected Stream<Biome> collectPossibleBiomes() {
        return Stream.concat(this.wrapped.possibleBiomes().stream(), Stream.of(Biomes.HELL, Biomes.SKY));
    }

    @Override
    public BiomeResolver createResolver() {
        return layer(this.wrapped.createResolver());
    }

    @Override
    public BiomeResolver createResolverForChunk(
        int minQuartX,
        int minQuartY,
        int minQuartZ,
        int quartSizeX,
        int quartSizeY,
        int quartSizeZ
    ) {
        return layer(
            this.wrapped.createResolverForChunk(minQuartX, minQuartY, minQuartZ, quartSizeX, quartSizeY, quartSizeZ)
        );
    }

    private static BiomeResolver layer(BiomeResolver middle) {
        return (quartX, quartY, quartZ) -> {
            if (quartY < BELOW_QUART_Y) {
                return Biomes.HELL;
            }

            if (quartY >= ABOVE_QUART_Y) {
                return Biomes.SKY;
            }

            return middle.getNoiseBiome(quartX, quartY, quartZ);
        };
    }
}
