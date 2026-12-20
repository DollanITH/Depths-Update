package sayys.ccapi.platform.compat;

import git.jbredwards.fluidlogged_api.api.capability.IFluidStateCapability;
import git.jbredwards.fluidlogged_api.api.util.FluidState;
import git.jbredwards.fluidlogged_api.api.util.FluidloggedUtils;
import git.jbredwards.fluidlogged_api.mod.FluidloggedAPI;
import git.jbredwards.fluidlogged_api.mod.common.message.SMessageSyncFluidStates;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.LoaderState;

/** Fluidlogged API, when installed: fluids inside blocks that are not fluids themselves. */
public final class FluidloggedCompat {
    public static final String MOD_ID = "fluidlogged_api";

    private FluidloggedCompat() {}

    /**
     * Tests whether a block holds a fluid through Fluidlogged API.
     *
     * @param world the world
     * @param pos the position
     * @return {@code true} if Fluidlogged API is installed and the block holds a fluid
     */
    public static boolean hasFluid(IBlockAccess world, BlockPos pos) {
        return Present.VALUE && Hooks.hasFluid(world, pos);
    }

    /**
     * Puts water into a block through Fluidlogged API; nothing without it.
     *
     * @param world the world
     * @param pos the position
     * @param here the block at the position
     */
    public static void logWater(World world, BlockPos pos, IBlockState here) {
        if (Present.VALUE) {
            Hooks.logWater(world, pos, here);
        }
    }

    /**
     * Sends a player the fluids of a chunk outside {@code 0..255}, which Fluidlogged API's own chunk sync leaves out;
     * nothing without Fluidlogged API.
     *
     * @param chunk the chunk the player starts watching
     * @param player the player
     */
    public static void syncRanges(Chunk chunk, EntityPlayerMP player) {
        if (Present.VALUE) {
            Hooks.syncRanges(chunk, player);
        }
    }

    private static final class Present {
        /** Without a mod loader, as in unit tests, no mod is installed. */
        private static final boolean VALUE = Loader.instance().hasReachedState(LoaderState.CONSTRUCTING)
            && Loader.isModLoaded(MOD_ID);
    }

    /** Loaded only when Fluidlogged API is present. */
    private static final class Hooks {
        private static boolean hasFluid(IBlockAccess world, BlockPos pos) {
            return !FluidState.get(world, pos).isEmpty();
        }

        private static void logWater(World world, BlockPos pos, IBlockState here) {
            FluidloggedUtils.setFluidState(world, pos, here, FluidState.of(FluidRegistry.WATER), false, 2);
        }

        /**
         * Sends each non-empty range store as Fluidlogged API's chunk sync message with the range's Y, which the
         * client resolves to its own store of that range. The message reads its store as {@code getContainer(0)} of
         * the capability it is given, so it is given the range store itself, which answers with itself.
         */
        private static void syncRanges(Chunk chunk, EntityPlayerMP player) {
            if (IFluidStateCapability.get(chunk) instanceof FluidStateRanges ranges) {
                ranges.ccapi$ranges().forEach((baseY, store) -> {
                    if (!store.getContainer(baseY).getSerializedPositions().isEmpty()) {
                        FluidloggedAPI.WRAPPER.sendTo(
                            new SMessageSyncFluidStates(chunk.x, baseY, chunk.z, store),
                            player
                        );
                    }
                });
            }
        }
    }
}
