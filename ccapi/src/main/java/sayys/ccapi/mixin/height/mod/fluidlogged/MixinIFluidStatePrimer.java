package sayys.ccapi.mixin.height.mod.fluidlogged;

import git.jbredwards.fluidlogged_api.api.world.IFluidStatePrimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Fluidlogged API keeps the fluids of a generation buffer in its own array of {@code 65536}; sized like the primer's
 * own, so that fluids below {@code y = 0} and above {@code y = 255} have room.
 */
@Mixin(value = IFluidStatePrimer.class, remap = false)
public abstract class MixinIFluidStatePrimer {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 65536))
    private int ccapi$expandFluidDataArray(int original) {
        return HeightManager.primerGeometry().arraySize();
    }
}
