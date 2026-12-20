package sayys.ccapi.mixin.biome;

import net.minecraft.network.play.server.SPacketChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the position of a chunk packet the server sends and whether it is a full chunk, so that the chunk's 3D biomes
 * go with it.
 */
@Mixin(SPacketChunkData.class)
public interface IMixinBiomeChunkData {
    @Accessor("chunkX")
    int ccapi$getBiomeChunkX();

    @Accessor("chunkZ")
    int ccapi$getBiomeChunkZ();

    @Accessor("fullChunk")
    boolean ccapi$isBiomeFullChunk();
}
