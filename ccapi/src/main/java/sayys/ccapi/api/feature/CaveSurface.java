package sayys.ccapi.api.feature;

import net.minecraft.util.EnumFacing;

/**
 * The floor or the ceiling of a cave.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.CaveSurface}.</p>
 */
public enum CaveSurface {
    /** The ceiling, above the cave. */
    CEILING(EnumFacing.UP, 1),
    /** The floor, below the cave. */
    FLOOR(EnumFacing.DOWN, -1);

    private final EnumFacing direction;
    private final int y;

    CaveSurface(EnumFacing direction, int y) {
        this.direction = direction;
        this.y = y;
    }

    /** Returns the direction from the cave towards this surface. */
    public EnumFacing direction() {
        return this.direction;
    }

    /**
     * Returns the step in Y from the cave towards this surface.
     *
     * @return {@code 1} for the ceiling, {@code -1} for the floor
     */
    public int y() {
        return this.y;
    }
}
