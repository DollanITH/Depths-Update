package sayys.ccapi.mixin.biome.client;

import net.minecraft.network.PacketBuffer;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.biome.ChunkBiomes;

/**
 * Fills the quarts of a chunk read from full chunk data from its 2D biomes, until the quart biomes the server
 * sends right after the chunk data replace them.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkClientBiomes {
    @Inject(method = "read", at = @At("TAIL"))
    private void ccapi$fillBiomesFromColumns(
        PacketBuffer buf,
        int availableSections,
        boolean groundUpContinuous,
        CallbackInfo ci
    ) {
        if (groundUpContinuous) {
            ChunkBiomes.fillUnsetFromColumns((Chunk) (Object) this);
        }
    }
}
