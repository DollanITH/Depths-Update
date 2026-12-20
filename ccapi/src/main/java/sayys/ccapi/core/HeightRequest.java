package sayys.ccapi.core;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

import sayys.ccapi.api.height.HeightLayout;

/**
 * Height settings requested by the configuration for a dimension, before they are resolved against
 * the world it applies to.
 *
 * @param minY the lowest block Y coordinate, a multiple of 16
 * @param topY the first Y above the world (exclusive top), a multiple of 16
 * @param logicalHeight the logical height counted from {@code minY}, or empty to derive it from the
 *     dimension's vanilla layout
 * @param voidDamageLevel the Y below which entities take void damage
 */
public record HeightRequest(int minY, int topY, OptionalInt logicalHeight, int voidDamageLevel) {
    /**
     * Validates the request.
     *
     * @throws IllegalArgumentException if it describes no valid layout
     */
    public HeightRequest {
        HeightContext.checkSections(minY, topY);
        Layouts.fromTop(minY, topY, logicalHeight.orElse(topY - minY));
    }

    /**
     * Resolves the layout of this request for a dimension.
     *
     * <p>Without an explicit logical height, dimensions whose vanilla logical height is their full
     * height (the Overworld, the End) get the full requested height, while dimensions with a lower
     * logical top (the Nether at {@code y = 128}) keep that top, so portals and teleports stay below the
     * roof even when the dimension is extended downwards.</p>
     *
     * @param vanilla the vanilla layout of the dimension
     * @return the layout
     */
    public HeightLayout layoutFor(HeightLayout vanilla) {
        int height = this.topY - this.minY;

        if (this.logicalHeight.isPresent()) {
            return Layouts.fromTop(this.minY, this.topY, this.logicalHeight.getAsInt());
        }

        if (vanilla.logicalHeight() >= vanilla.height()) {
            return Layouts.fromTop(this.minY, this.topY, height);
        }

        int logical = Math.clamp(Layouts.logicalTopY(vanilla) - this.minY, 0, height);

        return Layouts.fromTop(this.minY, this.topY, logical);
    }

    /**
     * Creates the request for a layout registered by code: its range and its explicit logical height.
     *
     * @param layout the registered layout
     * @param voidDamageLevel the default void damage level
     * @return the request
     */
    public static HeightRequest of(HeightLayout layout, int voidDamageLevel) {
        return new HeightRequest(
            layout.minY(),
            Layouts.topY(layout),
            OptionalInt.of(layout.logicalHeight()),
            voidDamageLevel
        );
    }

    /**
     * Combines registered layouts with configured requests. Configuration wins: a dimension configured
     * in both keeps its configured request.
     *
     * @param registered layouts registered by code, by dimension id
     * @param configured requests from the configuration, by dimension id
     * @param voidDamageLevel the default void damage level for registered layouts
     * @return the requests by dimension id
     */
    public static Map<Integer, HeightRequest> combine(
        Map<Integer, HeightLayout> registered,
        Map<Integer, HeightRequest> configured,
        int voidDamageLevel
    ) {
        Map<Integer, HeightRequest> combined = new HashMap<>();

        registered.forEach((dimensionId, layout) -> combined.put(dimensionId, of(layout, voidDamageLevel)));
        combined.putAll(configured);

        return Map.copyOf(combined);
    }
}
