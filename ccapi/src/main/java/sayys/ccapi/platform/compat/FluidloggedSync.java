package sayys.ccapi.platform.compat;

import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import sayys.ccapi.Reference;

/**
 * Sends a player who starts watching a chunk the fluids Fluidlogged API holds outside {@code 0..255}, after
 * Fluidlogged API has sent those of {@code 0..255}.
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public final class FluidloggedSync {
    private FluidloggedSync() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onChunkWatch(ChunkWatchEvent.Watch event) {
        Chunk chunk = event.getChunkInstance();

        if (chunk != null) {
            FluidloggedCompat.syncRanges(chunk, event.getPlayer());
        }
    }
}
