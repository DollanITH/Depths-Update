package sayys.ccapi.mixin.compat.celeritas;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.taumc.celeritas.impl.render.terrain.CeleritasWorldRenderer;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Celeritas' minimum build height is the bottom of the client world in extended worlds instead of {@code y = 0}.
 * Celeritas renders only the client's world.
 */
@Mixin(value = CeleritasWorldRenderer.class, remap = false)
public class MixinCeleritasWorldRenderer {
    @WrapMethod(method = "getMinimumBuildHeight")
    private int ccapi$fixMinBuildHeight(Operation<Integer> original) {
        if (HeightManager.isExtended(Minecraft.getMinecraft().world)) {
            return HeightManager.getMinY(Minecraft.getMinecraft().world);
        }

        return original.call();
    }
}
