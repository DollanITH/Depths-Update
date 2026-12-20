package sayys.ccapi.api.height;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import sayys.ccapi.api.policy.Policies;
import sayys.ccapi.api.policy.PolicyKeys;

/**
 * Registry of dimension heights and depth fills.
 *
 * <p>Register during mod loading, at the latest in post-initialization. Configuration files override what is registered
 * here, and a layout locked in a world save overrides both.</p>
 *
 * <pre>{@code
 * HeightLayouts.register(0, HeightLayout.MODERN_OVERWORLD);
 * HeightLayouts.registerDepthFill(0, DepthFill.EXTEND);
 * }</pre>
 */
public final class HeightLayouts {
    private HeightLayouts() {}

    /**
     * Registers the layout of a dimension. A later registration for the same dimension replaces an
     * earlier one.
     *
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(int dimensionId, HeightLayout layout) {
        Objects.requireNonNull(layout, "layout");

        Policies.dimension(dimensionId)
            .set(PolicyKeys.HEIGHT_EXTENDED, true)
            .set(PolicyKeys.MIN_Y, layout.minY())
            .set(PolicyKeys.MAX_Y, layout.minY() + layout.height())
            .set(PolicyKeys.LOGICAL_HEIGHT, OptionalInt.of(layout.logicalHeight()));
    }

    /**
     * Registers how chunks of generators other than the vanilla overworld generator are completed below
     * {@code y = 0} in a dimension. A later registration for the same dimension replaces an earlier one.
     *
     * @throws IllegalStateException if a server has already started loading
     */
    public static void registerDepthFill(int dimensionId, DepthFill fill) {
        Objects.requireNonNull(fill, "fill");

        Policies.dimension(dimensionId)
            .set(PolicyKeys.DEPTH_FILL, fill.mode())
            .set(PolicyKeys.DEPTH_FILL_BLOCK, Optional.ofNullable(fill.filler()));
    }
}
