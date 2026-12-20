package sayys.ccapi.mixin.height.client;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Calls the frustum's protected {@code getRenderChunk}, for the OptiFine neighbour links.
 */
@Mixin(ViewFrustum.class)
public interface IMixinViewFrustum {
    @Invoker
    RenderChunk invokeGetRenderChunk(BlockPos pos);
}
