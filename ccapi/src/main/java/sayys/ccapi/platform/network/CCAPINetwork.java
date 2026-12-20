package sayys.ccapi.platform.network;

import net.minecraft.network.Packet;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import sayys.ccapi.Reference;
import sayys.ccapi.core.HeightContextHolder;
import sayys.ccapi.platform.biome.ChunkBiomePacket;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Network channel of Caves & Cliffs API.
 */
public final class CCAPINetwork {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(Reference.MOD_ID);

    private CCAPINetwork() {}

    /** Registers all messages. Called once during pre-initialization. */
    public static void register() {
        CHANNEL.registerMessage(DimensionSettingsMessage.Handler.class, DimensionSettingsMessage.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(BiomeSettingsMessage.Handler.class, BiomeSettingsMessage.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(ChunkBiomesMessage.Handler.class, ChunkBiomesMessage.class, 2, Side.CLIENT);
    }

    /**
     * Creates the packet describing the height of a loaded server dimension.
     *
     * @param dimensionId the dimension id
     * @return the packet
     */
    public static Packet<?> dimensionSettingsPacket(int dimensionId) {
        World world = DimensionManager.getWorld(dimensionId);
        HeightManager.Attachment attachment = world instanceof HeightContextHolder holder
            ? new HeightManager.Attachment(holder.ccapi$heightContext(), holder.ccapi$isHeightExtended())
            : HeightManager.Attachment.VANILLA;

        return CHANNEL.getPacketFrom(new DimensionSettingsMessage(dimensionId, attachment));
    }

    /**
     * Creates the packet describing the 3D biome state of a loaded server dimension.
     *
     * @param dimensionId the dimension id
     * @return the packet
     */
    public static Packet<?> biomeSettingsPacket(int dimensionId) {
        World world = DimensionManager.getWorld(dimensionId);
        ClientBiomes.Settings settings = new ClientBiomes.Settings(
            WorldBiomes.isEnabled(world),
            WorldBiomes.zoomSeed(world)
        );

        return CHANNEL.getPacketFrom(new BiomeSettingsMessage(dimensionId, settings));
    }

    /**
     * Creates the packet carrying the quart biomes of a chunk.
     *
     * @param chunk the chunk of a world with 3D biomes
     * @return the packet
     */
    public static Packet<?> chunkBiomesPacket(Chunk chunk) {
        return CHANNEL.getPacketFrom(new ChunkBiomesMessage(chunk.x, chunk.z, ChunkBiomePacket.encode(chunk)));
    }
}
