package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Moves living entity bounds to the world height: the slow fall in unloaded chunks and the landing
 * search of random teleports (endermen, chorus fruit).
 */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {
    /**
     * {@code posY > 0.0} in unloaded chunks, the seventh {@code 0.0} of {@code travel} in the
     * Cleanroom 1.12.2 bytecode. MixinExtras expressions do not match double comparisons.
     */
    @ModifyConstant(method = "travel", constant = @Constant(doubleValue = 0.0, ordinal = 6))
    private double ccapi$unloadedFallFloor(double original) {
        return HeightManager.getMinY(((EntityLivingBase) (Object) this).world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "attemptTeleport", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$teleportFloor(int original) {
        return HeightManager.getMinY(((EntityLivingBase) (Object) this).world);
    }
}
