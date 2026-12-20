package sayys.ccapi.platform.compat;

import java.util.Map;

import git.jbredwards.fluidlogged_api.api.capability.IFluidStateCapability;

/**
 * Fluidlogged API's fluid store of a chunk, split by 256 blocks of height. Fluidlogged API packs a position into a
 * {@code char} with eight bits of Y, so one store holds a single range of 256 blocks: the chunk's own store keeps
 * {@code 0..255} and every other range of the extended height gets a store of its own.
 */
public interface FluidStateRanges {
    /**
     * Returns the stores of the ranges outside {@code 0..255} this chunk has created, by the first Y of their range.
     *
     * @return the stores, keyed by a multiple of 256
     */
    Map<Integer, IFluidStateCapability> ccapi$ranges();

    /**
     * Makes this store the one of the range starting at a Y: it decodes positions into that range and holds no ranges
     * of its own.
     *
     * @param baseY the first Y of the range, a multiple of 256
     */
    void ccapi$asRange(int baseY);
}
