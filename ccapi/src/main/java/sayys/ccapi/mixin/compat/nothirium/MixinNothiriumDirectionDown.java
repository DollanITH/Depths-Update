package sayys.ccapi.mixin.compat.nothirium;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Nothirium culls the down face of render chunks from section {@code 16} up; in extended worlds from the section above
 * the top of the world, {@code renderChunk.getSectionY() >= 16} becoming {@code >= maxSection + 1}. Nothirium renders
 * only the client's world.
 */
@Mixin(targets = "meldexun.nothirium.util.Direction$1", remap = false)
public abstract class MixinNothiriumDirectionDown {
    @Definition(id = "getSectionY", method = "Lmeldexun/nothirium/api/renderer/chunk/IRenderChunk;getSectionY()I")
    @Expression("?.getSectionY() >= @(16)")
    @ModifyExpressionValue(method = "isFaceCulled", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$aboveTopSection(int original) {
        return HeightManager.get(Minecraft.getMinecraft().world).maxSection() + 1;
    }
}
