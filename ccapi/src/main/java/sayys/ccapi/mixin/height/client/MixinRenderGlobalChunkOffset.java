package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The neighbours the render graph walks to from a render chunk: those from the bottom to the top of the world instead
 * of {@code 0..255}. Not applied with OptiFine, which rewrites the method.
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalChunkOffset {
    @Shadow
    private WorldClient world;

    /** {@code blockpos.getY() < 0} of {@code getRenderChunkOffset}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "getRenderChunkOffset", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$offsetMinY(int original) {
        return HeightManager.getMinY(this.world);
    }

    /** {@code blockpos.getY() >= 256} of {@code getRenderChunkOffset}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(method = "getRenderChunkOffset", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$offsetTopY(int original) {
        return HeightManager.getTopY(this.world);
    }
}
