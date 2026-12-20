package sayys.ccapi.core;

import java.util.Random;

/**
 * The numbers of vanilla's cave tunnels, shared by 1.12.2's caves and 26.4's cave carver: a tunnel is a chain of
 * ellipsoids whose direction drifts step by step and which splits once into two branches.
 */
public final class TunnelShape {
    /** The horizontal radius of a tunnel at its two ends, before its thickness adds to it in between. */
    public static final double END_RADIUS = 1.5;

    /** One tunnel in this many keeps its pitch longer, which makes it steep. */
    public static final int STEEP_CHANCE = 6;

    /** The share of its pitch a steep tunnel keeps per step. */
    public static final float STEEP_PITCH_KEEP = 0.92F;

    /** The share of its pitch any other tunnel keeps per step. */
    public static final float PITCH_KEEP = 0.7F;

    /** The share of the turn rates added to the direction per step. */
    public static final float TURN_RATE = 0.1F;

    /** The share of its pitch turn rate a tunnel keeps per step. */
    public static final float PITCH_TURN_KEEP = 0.9F;

    /** The share of its yaw turn rate a tunnel keeps per step. */
    public static final float YAW_TURN_KEEP = 0.75F;

    /** The largest random change of the pitch turn rate per step. */
    public static final float PITCH_TURN_JITTER = 2.0F;

    /** The largest random change of the yaw turn rate per step. */
    public static final float YAW_TURN_JITTER = 4.0F;

    /** The thinnest a branch starts. */
    public static final float BRANCH_MIN_THICKNESS = 0.5F;

    /** How much thicker than the thinnest a branch can start. */
    public static final float BRANCH_THICKNESS_RANGE = 0.5F;

    /** The divisor of the pitch a branch starts with. */
    public static final float BRANCH_PITCH_DIVISOR = 3.0F;

    /** One step in this many carves nothing. */
    public static final int SKIPPED_STEP_CHANCE = 4;

    /** The distance beyond a tunnel's thickness and a chunk's width at which a tunnel can still reach a chunk. */
    public static final float REACH_PADDING = 2.0F;

    /** One cave start in this many begins with a room. */
    public static final int ROOM_CHANCE = 4;

    /** The tunnels a room adds to its start, exclusive. */
    public static final int ROOM_EXTRA_TUNNELS = 4;

    /** How much thicker than one block a room can be. */
    public static final float ROOM_THICKNESS_RANGE = 6.0F;

    /** One tunnel in this many is widened. */
    public static final int WIDE_CHANCE = 10;

    /** How many times its thickness a widened tunnel can gain. */
    public static final float WIDE_THICKNESS_RANGE = 3.0F;

    /** The divisor of the random pitch a tunnel starts with, around level. */
    public static final float START_PITCH_DIVISOR = 4.0F;

    /** The divisor of a tunnel's full length that bounds how much shorter a tunnel is. */
    public static final int LENGTH_VARIATION_DIVISOR = 4;

    /** 1.12.2's random part of a tunnel's start thickness. */
    public static final float LEGACY_START_THICKNESS_RANGE = 2.0F;

    /** 1.12.2's smallest bound of the random start height of a cave above its lowest start. */
    public static final int LEGACY_MIN_START_RANGE = 8;

    /** 1.12.2's vertical scale of a room. */
    public static final double LEGACY_ROOM_HEIGHT_SCALE = 0.5;

    /** 1.12.2's floor of a tunnel: the share of its vertical radius below its middle it carves. */
    public static final double LEGACY_FLOOR_LEVEL = -0.7;

    /** The blocks below the top of an extended world where 1.12.2's tunnels stop. */
    public static final int LEGACY_EXTENDED_TOP_MARGIN = 5;

    /** The step argument that makes 1.12.2's {@code addTunnel} carve a room. */
    public static final int LEGACY_ROOM_STEP = -1;

    private TunnelShape() {}

    /**
     * Returns the step at which a tunnel splits into two branches: a random step in the middle half of its length.
     *
     * @param random the tunnel's random
     * @param length the tunnel's length in steps
     * @return the step
     */
    public static int splitStep(Random random, int length) {
        return random.nextInt(length / 2) + length / 4;
    }

    /**
     * Returns the length of a tunnel: up to a quarter shorter than the full length.
     *
     * @param random the cave's random
     * @param fullLength the full length in steps
     * @return the length
     */
    public static int length(Random random, int fullLength) {
        return fullLength - random.nextInt(fullLength / LENGTH_VARIATION_DIVISOR);
    }

    /**
     * Returns the thickness a branch starts with.
     *
     * @param random the tunnel's random
     * @return the thickness
     */
    public static float branchThickness(Random random) {
        return random.nextFloat() * BRANCH_THICKNESS_RANGE + BRANCH_MIN_THICKNESS;
    }

    /**
     * Returns the random change of a turn rate for one step: the difference of two random values, scaled by a third.
     *
     * @param random the tunnel's random
     * @param jitter the largest change
     * @return the change
     */
    public static float turnJitter(Random random, float jitter) {
        return (random.nextFloat() - random.nextFloat()) * random.nextFloat() * jitter;
    }
}
