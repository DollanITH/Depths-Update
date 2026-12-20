package sayys.ccapi.platform.network;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;

/**
 * Tells a client whether a dimension uses 3D biomes, and the seed of the per-block biome zoom, which
 * clients cannot derive since they do not know the world seed. Sent right before the client creates the
 * dimension's world.
 */
public final class BiomeSettingsMessage implements IMessage {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private int dimensionId;
    private ClientBiomes.Settings settings = new ClientBiomes.Settings(false, 0L);

    /** Creates an empty message for decoding. */
    public BiomeSettingsMessage() {}

    /**
     * Creates a message.
     *
     * @param dimensionId the dimension id
     * @param settings the 3D biome settings of the dimension's server world
     */
    public BiomeSettingsMessage(int dimensionId, ClientBiomes.Settings settings) {
        this.dimensionId = dimensionId;
        this.settings = settings;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.dimensionId = buf.readInt();
        this.settings = new ClientBiomes.Settings(buf.readBoolean(), buf.readLong());
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.dimensionId);
        buf.writeBoolean(this.settings.enabled());
        buf.writeLong(this.settings.zoomSeed());
    }

    /**
     * Stores the settings on the network thread, so they are known before the client world is created by the
     * following join or respawn packet on the main thread.
     */
    public static final class Handler implements IMessageHandler<BiomeSettingsMessage, IMessage> {
        /** Creates the handler; instantiated by the network wrapper. */
        public Handler() {}

        @Override
        public IMessage onMessage(BiomeSettingsMessage message, MessageContext context) {
            ClientBiomes.put(message.dimensionId, message.settings);

            if (message.settings.enabled()) {
                LOGGER.info("Dimension {} uses 3D biomes", message.dimensionId);
            }

            return null;
        }
    }
}
