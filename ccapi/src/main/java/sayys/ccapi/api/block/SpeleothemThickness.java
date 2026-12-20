package sayys.ccapi.api.block;

import java.util.Locale;

import net.minecraft.util.IStringSerializable;

/**
 * The parts of a speleothem from its tip to its base.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.block.state.properties.SpeleothemThickness}. The order
 * of the values is saved in block metadata and must not change.</p>
 */
public enum SpeleothemThickness implements IStringSerializable {
    /** A tip that meets the tip of an opposite speleothem of the same kind. */
    TIP_MERGE,
    /** The point at the free end of a speleothem. */
    TIP,
    /** The block after the tip. */
    FRUSTUM,
    /** The blocks between the frustum and the base. */
    MIDDLE,
    /** The base, at the ceiling or floor. */
    BASE;

    @Override
    public String getName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
