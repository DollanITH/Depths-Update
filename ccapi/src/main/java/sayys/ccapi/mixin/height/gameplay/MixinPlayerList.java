package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.management.PlayerList;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * A respawning player stuck in blocks is moved up to the top of the world instead of stopping at {@code y = 256}.
 */
@Mixin(PlayerList.class)
public abstract class MixinPlayerList {
    @ModifyConstant(method = "recreatePlayerEntity", constant = @Constant(doubleValue = 256.0))
    private double ccapi$displacementTopY(double original, @Local WorldServer world) {
        return HeightManager.getTopY(world);
    }
}
