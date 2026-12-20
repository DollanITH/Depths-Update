package sayys.ccapi.platform.height;

import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import sayys.ccapi.Reference;

/**
 * Resolves the height of a server world whose layout no Mixin resolved, because the {@code height} module is
 * disabled or its Mixins are switched off: locks its vanilla layout, and stops the server from loading it if it is
 * locked to an extended height, before its chunks are saved. Warns when a world that has used 3D biomes loads
 * without them.
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public final class LockedHeightGuard {
    private LockedHeightGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onWorldLoad(WorldEvent.Load event) {
        World world = event.getWorld();

        if (!world.isRemote) {
            ServerHeights.resolveUnresolved(
                world.getSaveHandler(),
                world.provider.getDimension(),
                world.getWorldInfo(),
                world.provider
            );
            ServerHeights.checkBiomesAvailable(world.getSaveHandler(), world.provider.getDimension());
        }
    }
}
