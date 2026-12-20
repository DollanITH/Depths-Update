package sayys.ccapi.platform.density;

import net.minecraft.world.gen.ChunkGeneratorSettings;
import net.minecraft.world.gen.NoiseGeneratorOctaves;
import org.jspecify.annotations.Nullable;

/** What vanilla's Overworld generator shapes its terrain with and keeps private: its settings and noises. */
public interface OverworldTerrainAccess {
    /**
     * Returns the generator's settings.
     *
     * @return the settings, or {@code null} before the generator has read them
     */
    @Nullable
    ChunkGeneratorSettings ccapi$terrainSettings();

    /**
     * Returns the noise between the lower and upper limit.
     *
     * @return the noise
     */
    NoiseGeneratorOctaves ccapi$mainNoise();

    /**
     * Returns the noise of the lower limit.
     *
     * @return the noise
     */
    NoiseGeneratorOctaves ccapi$minLimitNoise();

    /**
     * Returns the noise of the upper limit.
     *
     * @return the noise
     */
    NoiseGeneratorOctaves ccapi$maxLimitNoise();
}
