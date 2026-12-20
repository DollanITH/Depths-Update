package sayys.ccapi.mixin.compat.rtg;

import net.minecraft.world.gen.MapGenCaves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rtg.world.gen.MapGenCavesRTG;

import sayys.ccapi.platform.compat.CarverStarts;

/**
 * RTG's caves start at {@code nextInt(nextInt(120) + 8)}, from {@code y = 0} to {@code 127}, with vanilla's
 * {@code addTunnel}. In extended worlds the range reaches down by the depth the world gains, to {@code -64..127} at
 * {@code minY = -64}, with the same random draws; at vanilla height RTG's caves are untouched.
 */
@Mixin(MapGenCavesRTG.class)
public abstract class MixinMapGenCavesRTG extends MapGenCaves {
    @ModifyConstant(method = "recursiveGenerate", constant = @Constant(intValue = 120))
    private int ccapi$startRange(int range) {
        return range + CarverStarts.addedDepth(this.world);
    }

    /** The start Y, the second {@code double} the method stores after X. */
    @ModifyVariable(method = "recursiveGenerate", at = @At("STORE"), ordinal = 1)
    private double ccapi$startY(double y) {
        return y - CarverStarts.addedDepth(this.world);
    }
}
