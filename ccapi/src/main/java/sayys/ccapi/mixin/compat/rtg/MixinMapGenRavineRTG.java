package sayys.ccapi.mixin.compat.rtg;

import net.minecraft.world.gen.MapGenRavine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rtg.world.gen.MapGenRavineRTG;

import sayys.ccapi.platform.compat.CarverStarts;

/**
 * RTG's ravines start at {@code nextInt(nextInt(40) + 8) + 20}, from {@code y = 20} to {@code 67}. In extended worlds
 * the range reaches down by the depth the world gains, to {@code -44..67} at {@code minY = -64}, with the same random
 * draws; at vanilla height RTG's ravines are untouched.
 */
@Mixin(MapGenRavineRTG.class)
public abstract class MixinMapGenRavineRTG extends MapGenRavine {
    @ModifyConstant(method = "recursiveGenerate", constant = @Constant(intValue = 40))
    private int ccapi$startRange(int range) {
        return range + CarverStarts.addedDepth(this.world);
    }

    /** The start Y, the second {@code double} the method stores after X. */
    @ModifyVariable(method = "recursiveGenerate", at = @At("STORE"), ordinal = 1)
    private double ccapi$startY(double y) {
        return y - CarverStarts.addedDepth(this.world);
    }
}
