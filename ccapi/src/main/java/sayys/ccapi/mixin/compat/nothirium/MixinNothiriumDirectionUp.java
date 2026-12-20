package sayys.ccapi.mixin.compat.nothirium;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Nothirium culls the up face of render chunks below section {@code 0}; in extended worlds below the bottom of the
 * world, {@code renderChunk.getSectionY() < 0} becoming {@code < minSection}. Nothirium renders only the client's
 * world.
 */
@Mixin(targets = "meldexun.nothirium.util.Direction$2", remap = false)
public abstract class MixinNothiriumDirectionUp {
    @Definition(id = "getSectionY", method = "Lmeldexun/nothirium/api/renderer/chunk/IRenderChunk;getSectionY()I")
    @Expression("?.getSectionY() < @(0)")
    @ModifyExpressionValue(method = "isFaceCulled", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$belowBottomSection(int original) {
        return HeightManager.get(Minecraft.getMinecraft().world).minSection();
    }
}
