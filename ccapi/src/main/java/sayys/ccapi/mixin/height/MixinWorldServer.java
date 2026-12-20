package sayys.ccapi.mixin.height;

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

import sayys.ccapi.core.HeightContextHolder;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.height.ServerHeights;

/**
 * Resolves the height layout of a server world in its constructor and locks it in the world save.
 *
 * <p>Runs after {@code WorldProvider#setWorld}, whose {@code init()} sets up the provider (the Nether
 * marks itself there, which lowers its {@code getActualHeight()} to 128), and before the chunk
 * provider and generator are created, which are built for the resolved height.</p>
 */
@Mixin(WorldServer.class)
public abstract class MixinWorldServer {
    @Inject(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/WorldServer;createChunkProvider()Lnet/minecraft/world/chunk/IChunkProvider;"
        )
    )
    private void ccapi$resolveHeight(
        MinecraftServer server,
        ISaveHandler saveHandler,
        WorldInfo info,
        int dimensionId,
        Profiler profiler,
        CallbackInfo ci
    ) {
        if (this instanceof HeightContextHolder holder) {
            World world = (World) (Object) this;
            HeightManager.Attachment attachment = ServerHeights.resolve(
                saveHandler,
                dimensionId,
                info,
                world.provider,
                ServerHeights.hasSavedChunks(saveHandler, world.provider)
            );

            holder.ccapi$setHeightContext(attachment.context(), attachment.extended());
        }
    }
}
