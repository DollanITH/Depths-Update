package sayys.ccapi.mixin.height;

import net.minecraft.entity.item.EntityBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Boats float on water below {@code y = 0}.
 */
@Mixin(EntityBoat.class)
public abstract class MixinEntityBoat {
    /**
     * {@code checkInWater} starts the water level at {@code Double.MIN_VALUE}, the smallest positive double, and
     * raises it to the surface of each water block it finds. Below {@code y = 0} every surface is negative, so the
     * level stayed at zero and boats jumped and sank. Starting from the lowest double finds the real surface.
     */
    @ModifyConstant(method = "checkInWater", constant = @Constant(doubleValue = Double.MIN_VALUE))
    private double ccapi$lowestWaterLevel(double original) {
        return -Double.MAX_VALUE;
    }
}
