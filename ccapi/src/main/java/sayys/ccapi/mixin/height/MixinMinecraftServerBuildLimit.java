package sayys.ccapi.mixin.height;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import sayys.ccapi.platform.height.HeightManager;

/** Keeps server-level build-limit queries consistent with the tallest configured dimension. */
@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServerBuildLimit {
    @Inject(method = "getBuildLimit", at = @At("HEAD"), cancellable = true)
    private void ccapi$buildLimit(CallbackInfoReturnable<Integer> cir) {
        var height = HeightManager.getMaxContext();

        if (height.isExtended() && height.topY() > 256) {
            cir.setReturnValue(height.topY());
        }
    }
}
