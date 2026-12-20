package sayys.ccapi.platform.density;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.underground.UndergroundSettings;

class NoiseAquiferTest {
    private static UndergroundSettings underground;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        // lava level -54, sea level 63, no cave fluid
        underground = new UndergroundSettings(-54, 63, 0, new IBlockState[1], Set.of());
    }

    private static DensitySampler constant(float value) {
        return (context, x, y, z) -> value;
    }

    private static NoiseAquifer aquifer(float floodedness, float surfaceLevel) {
        NoiseAquifer.Samplers samplers = new NoiseAquifer.Samplers(
            constant(0.0F),
            constant(floodedness),
            constant(0.0F),
            constant(0.0F),
            null,
            constant(surfaceLevel)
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

    @Test
    void solidDensityStaysRock() {
        assertNull(aquifer(0.0F, 64.0F).computeSubstance(3, 0, 3, 0.5));
    }

    @Test
    void belowTheLavaLevelIsTheGlobalLava() {
        assertEquals(Blocks.LAVA.getDefaultState(), aquifer(-1.0F, 64.0F).computeSubstance(3, -60, 3, -1.0));
    }

    @Test
    void dryAquifersLeaveAir() {
        for (int y = -40; y <= 20; y += 7) {
            assertEquals(
                Blocks.AIR.getDefaultState(),
                aquifer(-1.0F, 100.0F).computeSubstance(5, y, 9, -1.0),
                "y " + y
            );
        }
    }

    @Test
    void fullyFloodedAquifersFillUpToTheSeaLevel() {
        for (int y = -40; y <= 20; y += 7) {
            IBlockState substance = aquifer(1.0F, 100.0F).computeSubstance(5, y, 9, -1.0);

            // Neighbouring aquifers share the sea level, so there are no barriers: every carved block holds water.
            assertEquals(Blocks.WATER.getDefaultState(), substance, "y " + y);
        }
    }

    @Test
    void onlyFluidWhereAquifersMeetMayFlow() {
        NoiseAquifer flooded = aquifer(1.0F, 100.0F);
        NoiseAquifer dry = aquifer(-1.0F, 100.0F);

        // One level everywhere: nothing to flow to.
        flooded.computeSubstance(5, 0, 9, -1.0);
        assertFalse(flooded.shouldScheduleFluidUpdate());
        dry.computeSubstance(5, 0, 9, -1.0);
        assertFalse(dry.shouldScheduleFluidUpdate());
        flooded.computeSubstance(3, 0, 3, 0.5);
        assertFalse(flooded.shouldScheduleFluidUpdate(), "solid");
    }
}
