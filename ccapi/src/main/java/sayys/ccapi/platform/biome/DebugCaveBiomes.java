package sayys.ccapi.platform.biome;

import net.minecraft.init.Biomes;

import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.Climate.Parameter;
import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Two vanilla biomes registered as cave biomes of the Overworld, at the parameters of modern vanilla's lush and
 * dripstone caves, for testing the cave-biome layer without a mod that registers any.
 */
public final class DebugCaveBiomes {
    private DebugCaveBiomes() {}

    /** Registers the stand-ins if {@code Debug > Test Cave Biomes} is on. */
    public static void registerIfEnabled() {
        if (!CCAPIConfig.DEBUG.testCaveBiomes) {
            return;
        }

        Parameter full = CaveBiomes.FULL_RANGE;
        CaveBiomes.register(0, Biomes.MESA, CaveBiomes.underground(full, full, Parameter.span(0.8F, 1.0F), full, full));
        CaveBiomes.register(
            0,
            Biomes.JUNGLE,
            CaveBiomes.underground(full, Parameter.span(0.7F, 1.0F), full, full, full)
        );
    }
}
