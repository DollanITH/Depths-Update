package sayys.ccapi.api.util;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;

/**
 * Resolves block references from configuration to block states.
 */
public final class BlockStates {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);

    private BlockStates() {}

    /**
     * Resolves a block reference in {@link BlockSpec} syntax.
     *
     * @param spec the reference
     * @return the state, or {@code null} for an unknown block or air
     */
    public static @Nullable IBlockState parse(String spec) {
        return parse(BlockSpec.parse(spec));
    }

    /**
     * Resolves a parsed block reference. Metadata the block does not accept falls back to its default
     * state with a warning.
     *
     * @param parsed the reference
     * @return the state, or {@code null} for an unknown block or air
     */
    // 1.12.2 turns metadata into a state only through Block#getStateFromMeta, deprecated as 'call through IBlockState'.
    @SuppressWarnings("deprecation")
    public static @Nullable IBlockState parse(BlockSpec parsed) {
        Block block = Block.getBlockFromName(parsed.name());

        if (block == null || block == Blocks.AIR) {
            return null;
        }

        if (!parsed.hasMeta()) {
            return block.getDefaultState();
        }

        IBlockState state;

        try {
            state = block.getStateFromMeta(parsed.meta());
        } catch (RuntimeException unsupported) {
            LOGGER.warn("Block {} rejected metadata {}, using its default state", parsed.name(), parsed.meta());

            return block.getDefaultState();
        }

        if (block.getMetaFromState(state) != parsed.meta()) {
            LOGGER.warn("Block {} has no metadata {}, using its default state", parsed.name(), parsed.meta());

            return block.getDefaultState();
        }

        return state;
    }
}
