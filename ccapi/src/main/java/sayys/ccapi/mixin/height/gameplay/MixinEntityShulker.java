package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.monster.EntityShulker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Shulkers teleport down to the bottom of the world.
 */
@Mixin(EntityShulker.class)
public abstract class MixinEntityShulker {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "tryTeleportToNewPosition", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$teleportFloor(int original) {
        return HeightManager.getMinY(((EntityShulker) (Object) this).world);
    }
}
