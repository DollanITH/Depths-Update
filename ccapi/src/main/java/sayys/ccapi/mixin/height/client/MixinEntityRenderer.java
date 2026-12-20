package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Measures the void fog from the bottom of the world instead of {@code y = 0}, as modern vanilla
 * does. Vanilla darkens the fog colour while {@code y * voidFogYFactor < 1}, which turns everything
 * below {@code y = 0} pitch black.
 *
 * <p>Not applied with OptiFine, which replaces the fog code.</p>
 */
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {
    @Shadow
    @Final
    private Minecraft mc;

    @Definition(id = "getVoidFogYFactor", method = "Lnet/minecraft/world/WorldProvider;getVoidFogYFactor()D")
    @Expression("? * ?.getVoidFogYFactor()")
    @ModifyExpressionValue(method = "updateFogColor", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double ccapi$voidFogFromWorldBottom(double scaledY) {
        int minY = HeightManager.getMinY(this.mc.world);

        return minY == 0 ? scaledY : scaledY - minY * this.mc.world.provider.getVoidFogYFactor();
    }
}
