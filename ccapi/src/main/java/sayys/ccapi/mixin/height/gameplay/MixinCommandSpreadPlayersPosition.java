package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * {@code /spreadplayers} searches for ground from the top to the bottom of the world.
 */
@Mixin(targets = "net.minecraft.command.CommandSpreadPlayers$Position")
public abstract class MixinCommandSpreadPlayersPosition {
    @ModifyConstant(method = {"getSpawnY", "isSafe"}, constant = @Constant(doubleValue = 256.0))
    private double ccapi$searchTopY(double original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = {"getSpawnY", "isSafe"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$searchFloor(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }
}
