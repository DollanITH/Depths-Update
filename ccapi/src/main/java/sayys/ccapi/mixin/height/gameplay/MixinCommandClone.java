package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.command.CommandClone;
import net.minecraft.command.ICommandSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * {@code /clone} accepts source and destination regions across the whole height of the sender's world.
 */
@Mixin(CommandClone.class)
public abstract class MixinCommandClone {
    @Definition(id = "minY", field = "Lnet/minecraft/world/gen/structure/StructureBoundingBox;minY:I")
    @Expression("?.minY >= @(0)")
    @ModifyExpressionValue(method = "execute", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$minY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getMinY(sender.getEntityWorld());
    }

    @Definition(id = "maxY", field = "Lnet/minecraft/world/gen/structure/StructureBoundingBox;maxY:I")
    @Expression("?.maxY < @(256)")
    @ModifyExpressionValue(method = "execute", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$topY(int original, @Local(argsOnly = true) ICommandSender sender) {
        return HeightManager.getTopY(sender.getEntityWorld());
    }
}
