package sayys.ccapi.core.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.minecraft.init.Bootstrap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomePlains;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.biome.ClassicClimate;
import sayys.ccapi.api.biome.Climate;
import sayys.ccapi.api.height.QuartPos;

class CaveBiomeSourceTest {
    private static final Climate.Parameter FULL = CaveBiomes.FULL_RANGE;
    /** Depth 0.5 under a surface at 100. */
    private static final int DEEP = QuartPos.fromBlock(36);

    private static Biome surface;
    private static Biome cave;
    private static Biome other;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        surface = new BiomePlains(false, new Biome.BiomeProperties("Surface"));
        cave = new BiomePlains(false, new Biome.BiomeProperties("Cave"));
        other = new BiomePlains(false, new Biome.BiomeProperties("Other cave"));
    }

    private static BiomeSource fixed(Biome biome) {
        return new BiomeSource() {
            @Override
            protected Stream<Biome> collectPossibleBiomes() {
                return Stream.of(biome);
            }

            @Override
            public BiomeResolver createResolver() {
                return (quartX, quartY, quartZ) -> biome;
            }
        };
    }

    private static ChunkTerrain flat(int surfaceY) {
        return new ChunkTerrain() {
            @Override
            public int chunkX() {
                return 2;
            }

            @Override
            public int chunkZ() {
                return -3;
            }

            @Override
            public int minY() {
                return -64;
            }

            @Override
            public int height() {
                return 384;
            }

            @Override
            public int surfaceY(int localX, int localZ) {
                return surfaceY;
            }
        };
    }

    private static CaveBiomeSource layer(Climate.ParameterPoint point) {
        return new CaveBiomeSource(
            fixed(surface),
            new ClassicClimate(99L),
            List.of(new Climate.Entry<>(point, cave)),
            Map.of(),
            63.0F
        );
    }

    @Test
    void caveBiomesBetweenTheSurfacePoints() {
        Climate.Parameter full = CaveBiomes.FULL_RANGE;
        BiomeResolver resolver = layer(CaveBiomes.underground(full, full, full, full, full)).createResolverForChunk(
            flat(100)
        );
        int quartX = QuartPos.fromSection(2);
        int quartZ = QuartPos.fromSection(-3);

        for (int y = -64; y < 320; y += 4) {
            Biome biome = resolver.getNoiseBiome(quartX, QuartPos.fromBlock(y), quartZ);
            float depth = ClassicClimate.depth(100.0F, y);

            if (Math.abs(depth - 0.1F) > 0.01F && Math.abs(depth - 0.95F) > 0.01F) {
                // nearer to the surface points at depth 0 and 1 than to 0.2..0.9, as in vanilla
                assertSame(depth > 0.1F && depth < 0.95F ? cave : surface, biome, "y " + y + ", depth " + depth);
            }
        }
    }

    @Test
    void anOffsetMakesACaveBiomeLoseToTheSurfacePoints() {
        Climate.Parameter full = CaveBiomes.FULL_RANGE;
        int quartY = QuartPos.fromBlock(36);

        // At depth 0.5 the surface points are 0.5 away: an offset below that keeps the cave biome, one above loses it.
        for (float offset : new float[]{0.0F, 0.4F, 0.6F}) {
            Climate.ParameterPoint point = Climate.parameters(
                full,
                full,
                full,
                full,
                CaveBiomes.UNDERGROUND_DEPTH,
                full,
                offset
            );
            Biome biome = layer(point).createResolverForChunk(flat(100))
                .getNoiseBiome(QuartPos.fromSection(2), quartY, QuartPos.fromSection(-3));

            assertSame(offset < 0.5F ? cave : surface, biome, "offset " + offset);
        }
    }

    @Test
    void anUnreachableClimateKeepsTheSurfaceBiome() {
        Climate.Parameter full = CaveBiomes.FULL_RANGE;
        Climate.Parameter never = Climate.Parameter.point(30.0F);
        BiomeResolver resolver = layer(CaveBiomes.underground(full, never, full, full, full)).createResolverForChunk(
            flat(64)
        );

        for (int y = -64; y < 64; y += 4) {
            assertSame(
                surface,
                resolver.getNoiseBiome(QuartPos.fromSection(2), QuartPos.fromBlock(y), QuartPos.fromSection(-3))
            );
        }
    }

    @Test
    void aSurfaceConditionKeepsACaveBiomeUnderItsSurfaceOnly() {
        Climate.ParameterPoint point = underground();

        assertSame(
            cave,
            conditioned(point, biome -> biome == surface).getNoiseBiome(
                QuartPos.fromSection(2),
                DEEP,
                QuartPos.fromSection(-3)
            )
        );
        assertSame(
            surface,
            conditioned(point, biome -> false).getNoiseBiome(QuartPos.fromSection(2), DEEP, QuartPos.fromSection(-3))
        );
    }

    @Test
    void whereTheSurfaceRefusesACaveBiomeTheNextNearestTakesItsPlace() {
        Climate.ParameterPoint near = underground();
        Climate.ParameterPoint far = Climate.parameters(
            FULL,
            FULL,
            FULL,
            FULL,
            CaveBiomes.UNDERGROUND_DEPTH,
            FULL,
            0.2F
        );
        List<Climate.Entry<Biome>> both = List.of(new Climate.Entry<>(near, cave), new Climate.Entry<>(far, other));
        CaveBiomeSource refusing = new CaveBiomeSource(
            fixed(surface),
            new ClassicClimate(99L),
            both,
            Map.of(cave, biome -> false),
            63.0F
        );
        CaveBiomeSource without = new CaveBiomeSource(
            fixed(surface),
            new ClassicClimate(99L),
            List.of(both.get(1)),
            Map.of(),
            63.0F
        );

        for (int quartX = -8; quartX < 8; quartX++) {
            BiomeResolver expected = without.createResolverForChunk(flat(100));

            assertSame(
                expected.getNoiseBiome(quartX, DEEP, 0),
                refusing.createResolverForChunk(flat(100)).getNoiseBiome(quartX, DEEP, 0)
            );
        }

        CaveBiomeSource.Choice choice = refusing.explain(0, DEEP, 0, 100.0F);

        assertSame(other, choice.caveBiome());
        assertSame(cave, choice.refusedBySurface());
    }

    private static Climate.ParameterPoint underground() {
        return CaveBiomes.underground(FULL, FULL, FULL, FULL, FULL);
    }

    private static BiomeResolver conditioned(
        Climate.ParameterPoint point,
        java.util.function.Predicate<Biome> condition
    ) {
        return new CaveBiomeSource(
            fixed(surface),
            new ClassicClimate(99L),
            List.of(new Climate.Entry<>(point, cave)),
            Map.of(cave, condition),
            63.0F
        ).createResolverForChunk(flat(100));
    }

    @Test
    void theQuartSurfaceIsTheAverageOfItsColumns() {
        ChunkTerrain terrain = new ChunkTerrain() {
            @Override
            public int chunkX() {
                return 0;
            }

            @Override
            public int chunkZ() {
                return 0;
            }

            @Override
            public int minY() {
                return 0;
            }

            @Override
            public int height() {
                return 256;
            }

            @Override
            public int surfaceY(int localX, int localZ) {
                return localX < 2 ? 60 : 70;
            }
        };

        assertEquals(65.0F, CaveBiomeSource.quartSurface(terrain, 0, 0));
        assertEquals(70.0F, CaveBiomeSource.quartSurface(terrain, 1, 3));
    }

    @Test
    void possibleBiomesIncludeTheCaveBiomes() {
        Climate.Parameter full = CaveBiomes.FULL_RANGE;

        assertEquals(2, layer(CaveBiomes.underground(full, full, full, full, full)).possibleBiomes().size());
    }
}
