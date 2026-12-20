package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Water may freeze and snow may settle across the whole world height. The target methods are Forge's, so the
 * expressions match the height checks without naming {@code BlockPos#getY}, which is renamed in production. The top
 * solid block search is {@code MixinWorldSurface}'s.
 */
@Mixin(World.class)
public abstract class MixinWorldGameplay {
    @Expression("?.?() >= @(0)")
    @ModifyExpressionValue(
        method = {"canBlockFreezeBody", "canSnowAtBody"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false
    )
    private int ccapi$minY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @Expression("?.?() < @(256)")
    @ModifyExpressionValue(
        method = {"canBlockFreezeBody", "canSnowAtBody"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        remap = false
    )
    private int ccapi$topY(int original) {
        return HeightManager.getTopY((World) (Object) this);
    }
}
