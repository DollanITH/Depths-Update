package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SimpleBlockFeatureTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    /** A world of one block everywhere. */
    private static World filledWith(IBlockState state) {
        return new World(null, null, new WorldProviderSurface(), new Profiler(), false) {
            @Override
            protected IChunkProvider createChunkProvider() {
                throw new UnsupportedOperationException();
            }

            @Override
            protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
                return false;
            }

            @Override
            public IBlockState getBlockState(BlockPos pos) {
                return state;
            }
        };
    }

    @Test
    void fullBlockReplacesSolidBlockAsModernVanilla() {
        // Modern vanilla's sulfur springs scatter tuff over the stone around them, and its sulfur pools put potent
        // sulfur in place of their floor.
        assertTrue(
            SimpleBlockFeature.canSurvive(
                filledWith(Blocks.STONE.getDefaultState()),
                BlockPos.ORIGIN,
                Blocks.COBBLESTONE.getDefaultState()
            )
        );
    }

    @Test
    void otherBlocksStillNeedAReplaceablePosition() {
        assertFalse(
            SimpleBlockFeature.canSurvive(
                filledWith(Blocks.STONE.getDefaultState()),
                BlockPos.ORIGIN,
                Blocks.CARPET.getDefaultState()
            )
        );
    }
}
