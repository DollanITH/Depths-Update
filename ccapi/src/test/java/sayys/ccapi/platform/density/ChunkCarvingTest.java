package sayys.ccapi.platform.density;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.chunk.ChunkPrimer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.underground.UndergroundSettings;

class ChunkCarvingTest {
    private static UndergroundSettings underground;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        underground = new UndergroundSettings(-54, 63, 0, new IBlockState[1], Set.of());
    }

    private static DensitySampler constant(float value) {
        return (context, x, y, z) -> value;
    }

    private static NoiseAquifer floodedAquifer() {
        NoiseAquifer.Samplers samplers = new NoiseAquifer.Samplers(
            constant(0.0F),
            constant(1.0F),
            constant(0.0F),
            constant(0.0F),
            null,
            constant(100.0F)
        );

        return new NoiseAquifer(
            samplers,
            SamplerContext.unbounded(),
            RandomSource.xoroshiro(1L).forkPositional(),
            underground,
            0,
            -64,
            0,
            15,
            30,
            15
        );
    }

    private static ChunkCarving carving(WaterColumns water, boolean carverAquifer) {
        return new ChunkCarving(null, 0, 0, water, floodedAquifer(), underground.lavaLevel(), 30, carverAquifer);
    }

    @Test
    void waterColumnsRememberTheWaterBeforeCarving() {
        ChunkPrimer primer = new ChunkPrimer();

        assertNull(WaterColumns.scan(primer, 0, 255));

        for (int y = 50; y <= 62; y++) {
            primer.setBlockState(3, y, 5, Blocks.WATER.getDefaultState());
        }

        WaterColumns water = WaterColumns.scan(primer, 0, 255);
        ChunkCarving carving = carving(water, true);

        assertTrue(carving.wasWater(3, 55, 5));
        assertFalse(carving.wasWater(3, 40, 5));
        assertFalse(carving.wasWater(4, 55, 5));
        // Fluid placed afterwards is not original water.
        primer.setBlockState(8, 20, 8, Blocks.WATER.getDefaultState());
        assertFalse(carving.wasWater(8, 20, 8));
    }

    @Test
    void theAquiferDecidesFromTheLavaLevelToItsCeiling() {
        ChunkCarving carving = carving(null, true);

        assertFalse(carving.decides(-55));
        assertTrue(carving.decides(-54));
        assertTrue(carving.decides(30));
        assertFalse(carving.decides(31));
        assertEquals(Blocks.WATER.getDefaultState(), carving.substance(5, 0, 9));
    }

    @Test
    void carversKeepTheirRulesWhenThePolicySaysSo() {
        assertFalse(carving(null, false).decides(0));
        assertFalse(carving(null, false).usedByCarvers());
    }
}
