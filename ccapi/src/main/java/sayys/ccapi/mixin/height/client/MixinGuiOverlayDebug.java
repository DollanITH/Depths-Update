package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiOverlayDebug;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The F3 screen shows light, biome and chunk details across the whole world height instead of
 * hiding them outside {@code 0..255}.
 *
 * <p>Not applied with OptiFine, which modifies the debug screen.</p>
 */
@Mixin(GuiOverlayDebug.class)
public abstract class MixinGuiOverlayDebug {
    @Shadow
    @Final
    private Minecraft mc;

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "call", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$debugMinY(int original) {
        return HeightManager.getMinY(this.mc.world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(method = "call", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$debugTopY(int original) {
        return HeightManager.getTopY(this.mc.world);
    }
}
