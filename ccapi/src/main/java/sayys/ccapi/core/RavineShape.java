package sayys.ccapi.core;

/**
 * The numbers of vanilla's ravines, shared by 1.12.2's ravines and 26.4's canyon carver, where they differ from
 * {@link TunnelShape}'s: a ravine turns more slowly than a tunnel, varies its radius per step, and is tall and narrow.
 */
public final class RavineShape {
    /** The share of its pitch a ravine keeps per step. */
    public static final float PITCH_KEEP = 0.7F;

    /** The share of the turn rates added to the direction per step. */
    public static final float TURN_RATE = 0.05F;

    /** The share of its pitch turn rate a ravine keeps per step. */
    public static final float PITCH_TURN_KEEP = 0.8F;

    /** The share of its yaw turn rate a ravine keeps per step. */
    public static final float YAW_TURN_KEEP = 0.5F;

    /** The smallest share of its radius a step of a ravine keeps. */
    public static final float RADIUS_MIN_SHARE = 0.75F;

    /** How much more of its radius than the smallest share a step can keep. */
    public static final float RADIUS_SHARE_RANGE = 0.25F;

    /** The squash of a ravine's vertical distances against its width. */
    public static final double VERTICAL_SQUASH = 6.0;

    /** 1.12.2's chance, one in this many, that a ravine's width changes from one layer to the next. */
    public static final int LEGACY_WIDTH_CHANGE_CHANCE = 3;

    /** 1.12.2's scale of a ravine's random start thickness. */
    public static final float LEGACY_THICKNESS_SCALE = 2.0F;

    /** 1.12.2's vertical scale of a ravine. */
    public static final double LEGACY_Y_SCALE = 3.0;

    private RavineShape() {}
}
