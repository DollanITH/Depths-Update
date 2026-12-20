package sayys.ccapi.api.placement;

import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightInfo;

/**
 * The vertical extent that generation works in, against which {@link VerticalAnchor}s resolve.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.WorldGenerationContext}.</p>
 *
 * @param minY the lowest Y
 * @param height the number of blocks from {@code minY} up
 */
public record WorldGenerationContext(int minY, int height, int seaLevel) {
    /**
     * Validates the arguments.
     *
     * @throws IllegalArgumentException if {@code height} is not positive
     */
    public WorldGenerationContext {
        if (height <= 0) {
            throw new IllegalArgumentException("Height must be positive: " + height);
        }
    }

    /** Returns the context of a world: its height and the sea level of its underground settings. */
    public static WorldGenerationContext of(World world) {
        HeightInfo height = CCAPI.getHeightInfo(world);

        return new WorldGenerationContext(height.minY(), height.height(), CCAPI.getUnderground(world).seaLevel());
    }

    /**
     * Returns the highest Y.
     *
     * @return {@code minY + height - 1}
     */
    public int maxY() {
        return this.minY + this.height - 1;
    }
}
