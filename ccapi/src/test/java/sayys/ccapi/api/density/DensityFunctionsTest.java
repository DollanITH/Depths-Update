package sayys.ccapi.api.density;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.biome.ClassicClimate;
import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.noise.RandomSource;

class DensityFunctionsTest {
    private static final ResourceLocation NOISE_ID = new ResourceLocation("examplemod", "noise");
    private static final NormalNoise NOISE = NormalNoise.builder().baseOctave(-4).octaveCount(2).build();

    private static float sample(DensityFunction function, int x, int y, int z) {
        return function.compile(new CompileContext(7L)).sample(SamplerContext.unbounded(), x, y, z);
    }

    /** A function of the position only: x + 10 y + 100 z. */
    private static DensityFunction linear() {
        return new DensityFunction() {
            @Override
            public DensitySampler compile(CompileContext context) {
                return (sampler, x, y, z) -> x + 10.0F * y + 100.0F * z;
            }
        };
    }

    private static ChunkTerrain flat(int chunkX, int chunkZ, int surfaceY) {
        return new ChunkTerrain() {
            @Override
            public int chunkX() {
                return chunkX;
            }

            @Override
            public int chunkZ() {
                return chunkZ;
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

    @Test
    void arithmeticFollowsVanilla() {
        DensityFunction two = DensityFunctions.constant(2.0F);

        assertEquals(5.0F, sample(two.add(3.0F), 0, 0, 0));
        assertEquals(-1.0F, sample(two.sub(DensityFunctions.constant(3.0F)), 0, 0, 0));
        assertEquals(6.0F, sample(two.mul(3.0F), 0, 0, 0));
        assertEquals(2.0F, sample(DensityFunctions.min(two, DensityFunctions.constant(4.0F)), 0, 0, 0));
        assertEquals(4.0F, sample(DensityFunctions.max(two, DensityFunctions.constant(4.0F)), 0, 0, 0));
        assertEquals(1.0F, sample(two.clamp(-1.0F, 1.0F), 0, 0, 0));
        assertEquals(8.0F, sample(two.cube(), 0, 0, 0));
        assertEquals(-1.0F, sample(DensityFunctions.constant(-2.0F).halfNegative(), 0, 0, 0));
        assertEquals(-0.5F, sample(DensityFunctions.constant(-2.0F).quarterNegative(), 0, 0, 0));
        assertEquals(0.5F - 1.0F / 24.0F, sample(two.squeeze(), 0, 0, 0));
        assertEquals(0.5F, sample(DensityFunctions.remap(DensityFunctions.zero(), -1.0F, 1.0F, 0.0F, 1.0F), 0, 0, 0));
        assertEquals(1.0F, sample(DensityFunctions.clampedMap(two, -1.0F, 1.0F, 0.0F, 1.0F), 0, 0, 0));
    }

    @Test
    void gradientsAndChoices() {
        DensityFunction gradient = DensityFunctions.yClampedGradient(-10, 30, 0.3F, 0.0F);

        assertEquals(0.3F, sample(gradient, 0, -50, 0));
        assertEquals(0.15F, sample(gradient, 0, 10, 0), 1.0E-6F);
        assertEquals(0.0F, sample(gradient, 0, 100, 0));

        DensityFunction choice = DensityFunctions.rangeChoice(
            linear(),
            0.0F,
            5.0F,
            DensityFunctions.constant(1.0F),
            DensityFunctions.constant(2.0F)
        );

        assertEquals(1.0F, sample(choice, 0, 0, 0));
        assertEquals(2.0F, sample(choice, 5, 0, 0));

        DensityFunction select = DensityFunctions.intervalSelect(
            linear(),
            new float[]{-0.5F, 0.0F, 0.5F},
            List.of(
                DensityFunctions.constant(0.75F),
                DensityFunctions.constant(1.0F),
                DensityFunctions.constant(1.5F),
                DensityFunctions.constant(2.0F)
            )
        );

        assertEquals(0.75F, sample(select, -1, 0, 0));
        assertEquals(1.5F, sample(select, 0, 0, 0));
        assertEquals(2.0F, sample(select, 1, 0, 0));
        assertThrows(
            IllegalArgumentException.class,
            () -> DensityFunctions.intervalSelect(linear(), new float[]{0.0F}, List.of())
        );
    }

    @Test
    void interpolationIsExactAtCornersAndLinearBetween() {
        DensityFunction interpolated = DensityFunctions.interpolated(linear(), 4, 8);
        DensitySampler sampler = interpolated.compile(new CompileContext(1L));
        SamplerContext chunk = SamplerContext.forChunks(63.0F);
        chunk.begin(flat(2, -3, 64));

        for (int[] pos : new int[][]{{32, 0, -48}, {33, -63, -45}, {47, 319, -33}, {35, 7, -46}, {100, 5, 100}}) {
            float expected = pos[0] + 10.0F * pos[1] + 100.0F * pos[2];

            // A linear function is reproduced exactly by trilinear interpolation, inside the chunk and outside it.
            assertEquals(expected, sampler.sample(chunk, pos[0], pos[1], pos[2]), 1.0E-2F);
            assertEquals(expected, sampler.sample(SamplerContext.unbounded(), pos[0], pos[1], pos[2]), 1.0E-2F);
        }

        assertThrows(IllegalArgumentException.class, () -> DensityFunctions.interpolated(linear(), 3, 8));
    }

    @Test
    void cornersAreSampledOncePerChunk() {
        int[] calls = new int[1];
        DensityFunction counting = new DensityFunction() {
            @Override
            public DensitySampler compile(CompileContext context) {
                return (sampler, x, y, z) -> {
                    calls[0]++;

                    return y;
                };
            }
        };
        DensitySampler sampler = DensityFunctions.interpolated(counting, 4, 8).compile(new CompileContext(1L));
        SamplerContext chunk = SamplerContext.forChunks(63.0F);
        chunk.begin(flat(0, 0, 64));

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 16; y++) {
                    sampler.sample(chunk, x, y, z);
                }
            }
        }

        assertEquals(5 * 5 * 3, calls[0], "corners of 4x4x2 cells");
    }

    @Test
    void noisesAreSeededByIdAsVanilla() {
        Noise direct = ClassicClimate.TEMPERATURE.create(
            RandomSource.xoroshiro(99L).forkPositional().fromHashOf("minecraft:temperature")
        );
        DensityFunction function = DensityFunctions.noise(
            new ResourceLocation("minecraft", "temperature"),
            ClassicClimate.TEMPERATURE,
            0.25,
            0.0
        );
        DensitySampler sampler = function.compile(new CompileContext(99L));

        assertEquals(direct.get(40 * 0.25, 0.0, -12 * 0.25), sampler.sample(SamplerContext.unbounded(), 40, 7, -12));

        CompileContext context = new CompileContext(5L);
        assertSame(context.noise(NOISE_ID, NOISE), context.noise(NOISE_ID, NOISE));
        assertThrows(
            IllegalArgumentException.class,
            () -> context.noise(NOISE_ID, NormalNoise.builder().baseOctave(-3).build())
        );
        DensityFunction noise = DensityFunctions.noise(NOISE_ID, NOISE);
        assertNotEquals(
            noise.compile(new CompileContext(7L)).sample(SamplerContext.unbounded(), 3, 4, 5),
            noise.compile(new CompileContext(6L)).sample(SamplerContext.unbounded(), 3, 4, 5),
            "another seed, another noise"
        );
    }

    @Test
    void depthReadsTheChunkAndCannotBeInterpolated() {
        DensitySampler depth = DensityFunctions.depthBelowSurface().compile(new CompileContext(1L));
        SamplerContext chunk = SamplerContext.forChunks(63.0F);
        chunk.begin(flat(1, 1, 80));

        assertEquals(30.0F, depth.sample(chunk, 20, 50, 20));
        assertEquals(13.0F, depth.sample(chunk, 0, 50, 0), "outside the chunk, the default surface");
        assertThrows(
            IllegalStateException.class,
            () -> DensityFunctions.interpolated(DensityFunctions.depthBelowSurface(), 4, 8)
                .compile(new CompileContext(1L))
        );
    }

    @Test
    void columnCachesSampleAtYZero() {
        DensitySampler cached = DensityFunctions.cache2d(linear()).compile(new CompileContext(1L));

        assertEquals(3.0F + 100.0F * 4.0F, cached.sample(SamplerContext.unbounded(), 3, 50, 4));
        assertEquals(3.0F + 100.0F * 4.0F, cached.sample(SamplerContext.unbounded(), 3, 90, 4));
    }
}
