package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.item.ItemChorusFruit;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Chorus fruit teleports down to the bottom of the world. The upper bound already follows the
 * logical height through {@code getActualHeight()}.
 */
@Mixin(ItemChorusFruit.class)
public abstract class MixinItemChorusFruit {
    @ModifyArg(
        method = "onItemUseFinish",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;clamp(DDD)D"),
        index = 1
    )
    private double ccapi$teleportMinY(double original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }
}
