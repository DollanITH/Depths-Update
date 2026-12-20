package sayys.ccapi.platform.network;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;

import sayys.ccapi.Reference;

/**
 * 3D biome settings received from the server the client is connected to.
 *
 * <p>Written on the network thread, read when a client world is constructed.</p>
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID, value = Side.CLIENT)
public final class ClientBiomes {
    private static final Map<Integer, Settings> SETTINGS = new ConcurrentHashMap<>();

    private ClientBiomes() {}

    /**
     * 3D biome settings of a dimension.
     *
     * @param enabled whether the dimension uses 3D biomes
     * @param zoomSeed the seed of the per-block biome zoom
     */
    public record Settings(boolean enabled, long zoomSeed) {}

    /**
     * Stores the settings of a dimension.
     *
     * @param dimensionId the dimension id
     * @param settings the settings
     */
    public static void put(int dimensionId, Settings settings) {
        SETTINGS.put(dimensionId, settings);
    }

    /**
     * Returns the received settings of a dimension.
     *
     * @param dimensionId the dimension id
     * @return the settings, if received
     */
    public static Optional<Settings> get(int dimensionId) {
        return Optional.ofNullable(SETTINGS.get(dimensionId));
    }

    /** Forgets all settings when the client leaves a server. */
    @SubscribeEvent
    public static void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        SETTINGS.clear();
    }
}
