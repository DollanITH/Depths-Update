package sayys.ccapi.api.underground;

/** How the heights of springs are drawn between their lowest and highest Y. */
public enum SpringHeight {
    /** 1.12.2's water springs: {@code nextInt(nextInt(range - 8) + 8)}, biased towards the bottom. */
    CLASSIC_WATER,
    /** 1.12.2's lava springs: {@code nextInt(nextInt(nextInt(range - 16) + 8) + 8)}, strongly biased towards the bottom. */
    CLASSIC_LAVA,
    /** Every height alike, as modern vanilla's water springs. */
    UNIFORM,
    /** Modern vanilla's {@code very_biased_to_bottom} with an inner of 8, as its lava springs. */
    VERY_BIASED_TO_BOTTOM
}
