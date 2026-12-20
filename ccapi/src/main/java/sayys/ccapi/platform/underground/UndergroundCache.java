package sayys.ccapi.platform.underground;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.underground.UndergroundSettings;

/**
 * Remembers the settings of the last world asked for, for code that reads them per block, such as
 * carvers, which work on one world at a time.
 */
public final class UndergroundCache {
    private @Nullable World world;
    private int version = -1;
    private UndergroundSettings settings = UndergroundSettings.VANILLA;

    /**
     * Returns the settings of a world, looking them up again when the world or the configuration changed.
     *
     * @param world the world
     * @return the settings
     */
    public UndergroundSettings get(@Nullable World world) {
        if (world != this.world || this.version != UndergroundManager.version()) {
            this.settings = UndergroundManager.get(world);
            this.world = world;
            this.version = UndergroundManager.version();
        }

        return this.settings;
    }
}
