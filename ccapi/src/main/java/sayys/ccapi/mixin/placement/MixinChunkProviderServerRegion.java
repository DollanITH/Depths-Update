package sayys.ccapi.mixin.placement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.placement.RegionFeatures;

/**
 * Marks every chunk a generator returns as pending for its region features ({@code RegionFeatures}), for every
 * generator. Changes nothing where no region feature is registered for the world or the policy keeps them in
 * population, since {@code RegionFeatures#generated} then marks nothing.
 *
 * <p>A modifier of the value {@code generateChunk} returns, so it composes with the {@code generation} module's
 * wrapper of the same call and the {@code biomes} module's modifier, and needs neither.</p>
 */
@Mixin(ChunkProviderServer.class)
public abstract class MixinChunkProviderServerRegion {
    @Shadow
    @Final
    public WorldServer world;

    @ModifyExpressionValue(
        method = "provideChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/IChunkGenerator;generateChunk(II)Lnet/minecraft/world/chunk/Chunk;"
        ),
        allow = 1
    )
    private @Nullable Chunk ccapi$markRegionFeatures(@Nullable Chunk chunk) {
        if (chunk != null) {
            RegionFeatures.generated(this.world, chunk.x, chunk.z);
        }

        return chunk;
    }
}
