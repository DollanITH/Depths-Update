package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The top solid or liquid block of a column searches down to the bottom of the world instead of {@code y = 0}, so
 * solid ground below {@code y = 0} counts, as for teleports, spawns and decoration that ask for it. Worlds of vanilla
 * height keep vanilla's bound.
 */
@Mixin(World.class)
public abstract class MixinWorldSurface {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "getTopSolidOrLiquidBlock", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$searchMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }
}
