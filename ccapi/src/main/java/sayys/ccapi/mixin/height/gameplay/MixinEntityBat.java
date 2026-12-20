package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.passive.EntityBat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Bats pick flight targets down to one block above the bottom of the world instead of {@code y = 1}.
 */
@Mixin(EntityBat.class)
public abstract class MixinEntityBat {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(1)")
    @ModifyExpressionValue(method = "updateAITasks", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$flightFloor(int original) {
        return HeightManager.getMinY(((EntityBat) (Object) this).world) + original;
    }
}
