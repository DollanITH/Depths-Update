package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.command.CommandFill;
import net.minecraft.command.ICommandSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * {@code /fill} accepts regions across the whole height of the sender's world.
 */
@Mixin(CommandFill.class)
public abstract class MixinCommandFill {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "execute", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$minY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getMinY(sender.getEntityWorld());
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(method = "execute", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$topY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getTopY(sender.getEntityWorld());
    }
}
