package sayys.ccapi.platform.network;

import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.biome.ChunkBiomePacket;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Applies received quart biomes to client chunks.
 */
@SideOnly(Side.CLIENT)
public final class ClientChunkBiomes {
    private ClientChunkBiomes() {}

    /**
     * Applies the quarts of a chunk on the main thread, after the chunk data queued before them, and redraws the
     * chunk with the new biomes.
     *
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param data the quarts in the form of {@code ChunkBiomePacket}
     */
    public static void schedule(int chunkX, int chunkZ, byte[] data) {
        Minecraft minecraft = Minecraft.getMinecraft();

        minecraft.addScheduledTask(() -> {
            WorldClient world = minecraft.world;
            Chunk chunk = world == null ? null : world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);

            if (chunk != null) {
                ChunkBiomePacket.read(chunk, new PacketBuffer(Unpooled.wrappedBuffer(data)));
                world.markBlockRangeForRenderUpdate(
                    SectionPos.sectionToBlockCoord(chunkX),
                    HeightManager.getMinY(world),
                    SectionPos.sectionToBlockCoord(chunkZ),
                    SectionPos.sectionToBlockCoord(chunkX) + SectionPos.SECTION_MAX_INDEX,
                    HeightManager.getTopY(world) - 1,
                    SectionPos.sectionToBlockCoord(chunkZ) + SectionPos.SECTION_MAX_INDEX
                );
            }
        });
    }
}
