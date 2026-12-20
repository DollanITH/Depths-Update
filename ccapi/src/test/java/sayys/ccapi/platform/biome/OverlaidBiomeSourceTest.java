package sayys.ccapi.platform.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import net.minecraft.init.Biomes;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.BiomeOverlay;
import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;

/** Overlays replace the biomes of the quarts they claim, in order, asked once per chunk. */
class OverlaidBiomeSourceTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static BiomeSource plains() {
        return new BiomeSource() {
            @Override
            protected Stream<Biome> collectPossibleBiomes() {
                return Stream.of(Biomes.PLAINS);
            }

            @Override
            public BiomeResolver createResolver() {
                return (quartX, quartY, quartZ) -> Biomes.PLAINS;
            }
        };
    }

    /** Desert in the quarts at quart Y 0 of chunk 0, 0, counting how often it is asked for a chunk. */
    private record Strip(AtomicInteger asked) implements BiomeOverlay {
        @Override
        public @Nullable ChunkOverlay forChunk(World world, int chunkX, int chunkZ) {
            this.asked.incrementAndGet();

            return chunkX == 0 && chunkZ == 0
                ? (quartX, quartY, quartZ, chosen) -> quartY == 0 ? Biomes.DESERT : null
                : null;
        }

        @Override
        public Collection<Biome> biomes(World world) {
            return Set.of(Biomes.DESERT);
        }
    }

    @Test
    void overlaysReplaceWhatTheyClaim() {
        AtomicInteger asked = new AtomicInteger();
        BiomeSource source = new OverlaidBiomeSource(null, plains(), List.of(new Strip(asked)));
        BiomeResolver resolver = source.createResolverForChunk(0, 0, 0, 4, 4, 4);

        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 4; z++) {
                assertEquals(Biomes.DESERT, resolver.getNoiseBiome(x, 0, z));
                assertEquals(Biomes.PLAINS, resolver.getNoiseBiome(x, 1, z));
            }
        }

        assertEquals(1, asked.get(), "asked once for the chunk");
        assertEquals(Biomes.PLAINS, resolver.getNoiseBiome(4, 0, 0), "another chunk keeps its biome");
        assertEquals(2, asked.get());
    }

    @Test
    void laterOverlaysSeeEarlierOnes() {
        BiomeOverlay jungle = new BiomeOverlay() {
            @Override
            public @Nullable ChunkOverlay forChunk(World world, int chunkX, int chunkZ) {
                return (quartX, quartY, quartZ, chosen) -> chosen == Biomes.DESERT ? Biomes.JUNGLE : null;
            }

            @Override
            public Collection<Biome> biomes(World world) {
                return Set.of(Biomes.JUNGLE);
            }
        };
        BiomeSource source = new OverlaidBiomeSource(null, plains(), List.of(new Strip(new AtomicInteger()), jungle));
        BiomeResolver resolver = source.createResolver();

        assertEquals(Biomes.JUNGLE, resolver.getNoiseBiome(1, 0, 1));
        assertEquals(Biomes.PLAINS, resolver.getNoiseBiome(1, 1, 1));
        assertTrue(source.possibleBiomes().containsAll(Set.of(Biomes.PLAINS, Biomes.DESERT, Biomes.JUNGLE)));
    }
}
