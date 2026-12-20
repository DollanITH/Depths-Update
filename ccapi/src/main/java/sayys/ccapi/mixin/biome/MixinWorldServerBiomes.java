package sayys.ccapi.mixin.biome;

import net.minecraft.profiler.Profiler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.WorldInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Resolves the 3D biome state of a server world before its chunk provider exists, so that no chunk is
 * generated or loaded with the wrong state.
 */
@Mixin(WorldServer.class)
public abstract class MixinWorldServerBiomes {
    @Inject(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/WorldServer;createChunkProvider()Lnet/minecraft/world/chunk/IChunkProvider;"
        )
    )
    private void ccapi$resolveBiomes(
        MinecraftServer server,
        ISaveHandler saveHandler,
        WorldInfo info,
        int dimensionId,
        Profiler profiler,
        CallbackInfo ci
    ) {
        WorldBiomes.attachServer((World) (Object) this, saveHandler, dimensionId);
    }
}
