package sayys.ccapi.platform.network;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The quart biomes of a chunk, sent right after its full chunk data. Clients apply it on the main thread, where
 * the chunk data was applied before it, since both are queued in the order they arrive.
 */
public final class ChunkBiomesMessage implements IMessage {
    /** The bytes of a variable-length int, which holds any length. */
    private static final int MAX_LENGTH_BYTES = 5;

    private int chunkX;
    private int chunkZ;
    private byte[] data = new byte[0];

    /** Creates an empty message for decoding. */
    public ChunkBiomesMessage() {}

    /**
     * Creates a message.
     *
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param data the quarts in the form of {@code ChunkBiomePacket}
     */
    public ChunkBiomesMessage(int chunkX, int chunkZ, byte[] data) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.data = data;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.chunkX = buf.readInt();
        this.chunkZ = buf.readInt();
        this.data = new byte[ByteBufUtils.readVarInt(buf, MAX_LENGTH_BYTES)];
        buf.readBytes(this.data);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.chunkX);
        buf.writeInt(this.chunkZ);
        ByteBufUtils.writeVarInt(buf, this.data.length, MAX_LENGTH_BYTES);
        buf.writeBytes(this.data);
    }

    /** Applies the quarts on the client's main thread. */
    public static final class Handler implements IMessageHandler<ChunkBiomesMessage, IMessage> {
        /** Creates the handler; instantiated by the network wrapper. */
        public Handler() {}

        @Override
        public IMessage onMessage(ChunkBiomesMessage message, MessageContext context) {
            ClientChunkBiomes.schedule(message.chunkX, message.chunkZ, message.data);

            return null;
        }
    }
}
