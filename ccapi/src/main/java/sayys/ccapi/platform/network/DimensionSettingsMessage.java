package sayys.ccapi.platform.network;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.Layouts;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.mixin.EngineFeature;
import sayys.ccapi.platform.mixin.EngineRequirements;

/**
 * Tells the client the height of a dimension before it creates the client world for it, so client
 * chunks are stored and rendered with the layout the server locked, whatever the client's own
 * configuration says.
 */
public final class DimensionSettingsMessage implements IMessage {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private int dimensionId;
    private HeightManager.Attachment attachment = HeightManager.Attachment.VANILLA;

    /** Creates an empty message for decoding. */
    public DimensionSettingsMessage() {}

    /**
     * Creates a message.
     *
     * @param dimensionId the dimension id
     * @param attachment the height state of the dimension's server world
     */
    public DimensionSettingsMessage(int dimensionId, HeightManager.Attachment attachment) {
        this.dimensionId = dimensionId;
        this.attachment = attachment;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.dimensionId = buf.readInt();
        boolean extended = buf.readBoolean();
        HeightLayout layout = Layouts.fromTop(buf.readInt(), buf.readInt(), buf.readInt());
        HeightContext context = new HeightContext(layout, HeightManager.sectionOrder(true), buf.readInt());
        this.attachment = new HeightManager.Attachment(context, extended);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        HeightContext context = this.attachment.context();

        buf.writeInt(this.dimensionId);
        buf.writeBoolean(this.attachment.extended());
        buf.writeInt(context.minY());
        buf.writeInt(context.topY());
        buf.writeInt(context.logicalHeight());
        buf.writeInt(context.voidDamageLevel());
    }

    /**
     * Stores the settings on the network thread, so they are known before the client world is
     * created by the following join or respawn packet on the main thread.
     */
    public static final class Handler implements IMessageHandler<DimensionSettingsMessage, IMessage> {
        /** Creates the handler; instantiated by the network wrapper. */
        public Handler() {}

        @Override
        public IMessage onMessage(DimensionSettingsMessage message, MessageContext context) {
            ClientDimensions.put(message.dimensionId, message.attachment);
            LOGGER.info(
                "Received height of dimension {}: {} (extended: {})",
                message.dimensionId,
                message.attachment.context(),
                message.attachment.extended()
            );

            if (message.attachment.extended()
                && !EngineRequirements.isAvailable(EngineFeature.CLIENT_EXTENDED_RENDERING)) {
                LOGGER.warn(
                    "Dimension {} is extended, but the Mixins {} are switched off: this client draws nothing outside "
                        + "0..255, or nothing at all",
                    message.dimensionId,
                    EngineRequirements.missing(EngineFeature.CLIENT_EXTENDED_RENDERING)
                );
            }

            return null;
        }
    }
}
