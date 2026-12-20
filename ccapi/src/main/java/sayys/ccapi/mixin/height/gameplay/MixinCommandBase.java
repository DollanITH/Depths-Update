package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Lets block positions of all commands use the sender's world height instead of {@code 0..256}: the bounds of the
 * {@code parseDouble(base, arg, 0, 256, false)} that parses Y in {@code parseBlockPos}. Worlds of vanilla height keep
 * vanilla's bounds.
 */
@Mixin(CommandBase.class)
public abstract class MixinCommandBase {
    @Definition(id = "parseDouble", method = "Lnet/minecraft/command/CommandBase;parseDouble(DLjava/lang/String;IIZ)D")
    @Expression("parseDouble(?, ?, @(0), 256, ?)")
    @ModifyExpressionValue(method = "parseBlockPos", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private static int ccapi$minY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getMinY(sender.getEntityWorld());
    }

    @Definition(id = "parseDouble", method = "Lnet/minecraft/command/CommandBase;parseDouble(DLjava/lang/String;IIZ)D")
    @Expression("parseDouble(?, ?, 0, @(256), ?)")
    @ModifyExpressionValue(method = "parseBlockPos", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private static int ccapi$maxY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getTopY(sender.getEntityWorld());
    }
}
