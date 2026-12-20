package sayys.ccapi.platform.network;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;

import sayys.ccapi.Reference;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Dimension height settings received from the server the client is connected to.
 *
 * <p>Written on the network thread, read when a client world is constructed.</p>
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID, value = Side.CLIENT)
public final class ClientDimensions {
    private static final Map<Integer, HeightManager.Attachment> SETTINGS = new ConcurrentHashMap<>();

    private ClientDimensions() {}

    /**
     * Stores the settings of a dimension.
     *
     * @param dimensionId the dimension id
     * @param attachment the height state the server resolved for it
     */
    public static void put(int dimensionId, HeightManager.Attachment attachment) {
        SETTINGS.put(dimensionId, attachment);
    }

    /**
     * Returns the received settings of a dimension.
     *
     * @param dimensionId the dimension id
     * @return the height state, if received
     */
    public static Optional<HeightManager.Attachment> get(int dimensionId) {
        return Optional.ofNullable(SETTINGS.get(dimensionId));
    }

    /** Forgets all settings when the client leaves a server. */
    @SubscribeEvent
    public static void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        SETTINGS.clear();
    }
}
