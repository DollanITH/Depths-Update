package sayys.ccapi.mixin.height.gameplay;

import net.minecraft.entity.item.EntityMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Minecarts repeat the void damage check of {@code Entity}; moves it to the world's void damage
 * level, like every other entity.
 */
@Mixin(EntityMinecart.class)
public abstract class MixinEntityMinecart {
    @ModifyConstant(method = "onUpdate", constant = @Constant(doubleValue = -64.0))
    private double ccapi$voidDamageY(double original) {
        return HeightManager.getVoidDamageLevel(((EntityMinecart) (Object) this).world);
    }
}
