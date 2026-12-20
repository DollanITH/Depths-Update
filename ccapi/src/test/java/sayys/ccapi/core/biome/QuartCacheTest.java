package sayys.ccapi.core.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.init.Biomes;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.biome.Biome;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.BiomeResolver;

class QuartCacheTest {
    private static List<Biome> biomes;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        biomes = List.of(Biomes.PLAINS, Biomes.DESERT, Biomes.SWAMPLAND, Biomes.JUNGLE, Biomes.TAIGA);
    }

    /** Biomes in bodies larger than a quart, so that blocks have alike and mixed quarts around them. */
    private static Biome patches(int quartX, int quartY, int quartZ) {
        return scattered(quartX >> 1, quartY >> 2, quartZ >> 1);
    }

    private static Biome scattered(int quartX, int quartY, int quartZ) {
        return biomes.get(Math.floorMod(Objects.hash(quartX, quartY, quartZ), biomes.size()));
    }

    @Test
    void everyBlockOfAChunkKeepsItsBiomeAndEveryQuartIsAskedOnce() {
        Map<List<Integer>, Integer> asked = new HashMap<>();
        BiomeResolver source = (x, y, z) -> {
            asked.merge(List.of(x, y, z), 1, Integer::sum);

            return scattered(x, y, z);
        };
        BiomeManager cached = new BiomeManager(new QuartCache(source, -3, 5, -64, 319), 42L);
        BiomeManager direct = new BiomeManager(QuartCacheTest::scattered, 42L);

        for (int x = -48; x < -32; x++) {
            for (int z = 80; z < 96; z++) {
                for (int y = -64; y <= 319; y++) {
                    assertSame(direct.getBiome(x, y, z), cached.getBiome(x, y, z), x + " " + y + " " + z);
                }
            }
        }

        asked.forEach((quart, times) -> assertEquals(1, times, quart.toString()));
    }

    @Test
    void theCommonBiomeIsTheBlocksBiome() {
        QuartCache cache = new QuartCache(QuartCacheTest::patches, -3, 5, -64, 319);
        BiomeManager direct = new BiomeManager(QuartCacheTest::patches, 42L);
        int alike = 0;
        int mixed = 0;

        for (int x = -48; x < -32; x++) {
            for (int z = 80; z < 96; z++) {
                for (int y = -64; y <= 319; y++) {
                    Biome common = cache.commonBiome(x, y, z);

                    if (common == null) {
                        mixed++;
                    } else {
                        alike++;
                        assertSame(direct.getBiome(x, y, z), common, x + " " + y + " " + z);
                    }
                }
            }
        }

        assertTrue(alike > 0 && mixed > 0);
    }

    @Test
    void quartsBeyondTheChunkComeFromTheSource() {
        QuartCache cache = new QuartCache(QuartCacheTest::scattered, 0, 0, 0, 255);

        for (int distance : new int[]{-100, -2, 5, 6, 65, 100}) {
            assertSame(scattered(distance, 10, 0), cache.getNoiseBiome(distance, 10, 0));
            assertSame(scattered(0, distance, 0), cache.getNoiseBiome(0, distance, 0));
            assertSame(scattered(0, 10, distance), cache.getNoiseBiome(0, 10, distance));
        }
    }
}
