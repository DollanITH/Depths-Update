package sayys.ccapi.core;

import sayys.ccapi.api.height.HeightLayout;

/**
 * Conversions between {@link HeightLayout} and the exclusive tops the engine computes with: the first
 * Y above the world, as 1.12.2 reports it through {@code World#getHeight()}.
 */
public final class Layouts {
    private Layouts() {}

    /**
     * Creates a layout from its lowest block and its exclusive top.
     *
     * @param minY the lowest block Y coordinate
     * @param topY the first Y above the world
     * @param logicalHeight the logical height in blocks counted from {@code minY}
     * @return the layout
     */
    public static HeightLayout fromTop(int minY, int topY, int logicalHeight) {
        return new HeightLayout(minY, topY - minY, logicalHeight);
    }

    /**
     * Creates a layout from its lowest block and its exclusive top, with the whole height logical.
     *
     * @param minY the lowest block Y coordinate
     * @param topY the first Y above the world
     * @return the layout
     */
    public static HeightLayout fromTop(int minY, int topY) {
        return HeightLayout.of(minY, topY - minY);
    }

    /**
     * Returns the first Y above a layout.
     *
     * @param layout the layout
     * @return {@code minY + height}
     */
    public static int topY(HeightLayout layout) {
        return layout.minY() + layout.height();
    }

    /**
     * Returns the first Y above a layout's logical height, as {@code WorldProvider#getActualHeight()}
     * reports it.
     *
     * @param layout the layout
     * @return {@code minY + logicalHeight}
     */
    public static int logicalTopY(HeightLayout layout) {
        return layout.minY() + layout.logicalHeight();
    }
}
