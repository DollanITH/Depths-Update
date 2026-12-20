package sayys.ccapi.mixin.compat.nothirium;

import meldexun.nothirium.mc.renderer.ChunkRenderManager;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Nothirium allocates its render chunks as a cube of the render distance. The vertical render distance becomes at most
 * half the client world's sections, rounded up, so that a world of any height gets the render chunks it can show and
 * no more.
 */
@Mixin(value = ChunkRenderManager.class, remap = false)
public abstract class MixinNothiriumChunkRenderManager {
    /** The vertical render distance {@code allChanged} passes to {@code renderChunkProvider.init}. */
    @ModifyArg(
        method = "allChanged",
        at = @At(value = "INVOKE", target = "Lmeldexun/nothirium/api/renderer/chunk/IRenderChunkProvider;init(III)V"),
        index = 1,
        allow = 1
    )
    private static int ccapi$verticalRenderDistance(int renderDistance) {
        Minecraft mc = Minecraft.getMinecraft();
        HeightContext heightContext = mc.world != null ? HeightManager.get(mc.world) : HeightContext.VANILLA;

        return Math.min(renderDistance, (heightContext.totalStorageSections() + 1) / 2);
    }
}
