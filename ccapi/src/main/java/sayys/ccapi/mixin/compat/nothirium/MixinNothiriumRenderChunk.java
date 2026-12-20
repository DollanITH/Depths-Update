package sayys.ccapi.mixin.compat.nothirium;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import meldexun.nothirium.mc.renderer.chunk.RenderChunk;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Nothirium's render chunks outside sections {@code 0..15} skip their visibility pass and count as all visible; in
 * extended worlds those outside the world's sections do. Nothirium renders only the client's world.
 */
@Mixin(value = RenderChunk.class, remap = false)
public abstract class MixinNothiriumRenderChunk {
    /** {@code getSectionY() < 0} of {@code markDirty}. */
    @Definition(id = "getSectionY", method = "Lmeldexun/nothirium/mc/renderer/chunk/RenderChunk;getSectionY()I")
    @Expression("this.getSectionY() < @(0)")
    @ModifyExpressionValue(method = "markDirty", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$minSection(int original) {
        return HeightManager.get(Minecraft.getMinecraft().world).minSection();
    }

    /** {@code getSectionY() >= 16} of {@code markDirty}. */
    @Definition(id = "getSectionY", method = "Lmeldexun/nothirium/mc/renderer/chunk/RenderChunk;getSectionY()I")
    @Expression("this.getSectionY() >= @(16)")
    @ModifyExpressionValue(method = "markDirty", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$aboveMaxSection(int original) {
        return HeightManager.get(Minecraft.getMinecraft().world).maxSection() + 1;
    }
}
