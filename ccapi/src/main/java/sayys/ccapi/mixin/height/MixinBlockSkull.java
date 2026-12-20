package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockSkull;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * A wither can be built, and a dispenser can place the skull that completes one, from two blocks above the bottom of
 * the world instead of {@code y = 2}, so that withers can be summoned below {@code y = 0}. Worlds of vanilla height
 * keep vanilla's bound.
 */
@Mixin(BlockSkull.class)
public abstract class MixinBlockSkull {
    /** {@code pos.getY() >= 2} of {@code checkWitherSpawn} and {@code canDispenserPlace}, the room for the body. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(2)")
    @ModifyExpressionValue(
        method = {"checkWitherSpawn", "canDispenserPlace"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2
    )
    private int ccapi$witherMinY(int original, @Local(argsOnly = true) World worldIn) {
        return HeightManager.getMinY(worldIn) + original;
    }
}
