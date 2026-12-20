package sayys.ccapi.mixin.height.gameplay;

import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * A new player stuck in blocks is moved up to the top of the world instead of stopping at {@code y = 255}.
 */
@Mixin(EntityPlayerMP.class)
public abstract class MixinEntityPlayerMP {
    @ModifyConstant(method = "<init>", constant = @Constant(doubleValue = 255.0))
    private double ccapi$displacementTopY(double original) {
        return HeightManager.getTopY(((EntityPlayerMP) (Object) this).world) - 1;
    }
}
