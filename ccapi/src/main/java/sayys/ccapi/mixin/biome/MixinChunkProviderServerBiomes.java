package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.biome.ChunkBiomes;
import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Fills the quart biomes of newly generated chunks right after any generator returns them, like modern
 * {@code ChunkAccess#fillBiomesFromNoise}. Generators write the 2D biome array after constructing the chunk,
 * so the fill and the surface view happen here rather than in the chunk constructor.
 */
@Mixin(ChunkProviderServer.class)
public abstract class MixinChunkProviderServerBiomes {
    @Shadow
    @Final
    public WorldServer world;

    @ModifyExpressionValue(
        method = "provideChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/IChunkGenerator;generateChunk(II)Lnet/minecraft/world/chunk/Chunk;"
        )
    )
    private Chunk ccapi$fillBiomes(Chunk chunk) {
        if (chunk != null && WorldBiomes.isEnabled(this.world)) {
            ChunkBiomes.generate(chunk);
        }

        return chunk;
    }
}
