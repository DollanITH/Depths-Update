package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.DebugRendererChunkBorder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import sayys.ccapi.platform.client.ExtendedChunkBorderRenderer;
import sayys.ccapi.platform.height.HeightManager;

/**
 * The chunk border overlay (F3 + G) of extended worlds draws its lines from the bottom to the top of the world. Worlds
 * of vanilla height draw vanilla's.
 */
@Mixin(DebugRendererChunkBorder.class)
public abstract class MixinDebugRendererChunkBorder {
    @Shadow
    @Final
    private Minecraft minecraft;

    @WrapMethod(method = "render")
    private void ccapi$renderChunkBorder(float partialTicks, long finishTimeNano, Operation<Void> original) {
        if (HeightManager.isExtended(this.minecraft.world)) {
            ExtendedChunkBorderRenderer.render(this.minecraft, partialTicks);
        } else {
            original.call(partialTicks, finishTimeNano);
        }
    }
}
