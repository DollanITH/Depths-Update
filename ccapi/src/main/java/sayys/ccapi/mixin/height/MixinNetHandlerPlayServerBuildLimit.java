package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Lets players dig and place blocks up to the top of the extended world they are in, instead of the
 * server-wide build limit. Unextended worlds keep the configured build limit.
 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServerBuildLimit {
    @Shadow
    public EntityPlayerMP player;

    @ModifyExpressionValue(
        method = {"processPlayerDigging", "processTryUseItemOnBlock"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getBuildLimit()I")
    )
    private int ccapi$worldBuildLimit(int original) {
        return HeightManager.isExtended(this.player.world) ? HeightManager.getTopY(this.player.world) : original;
    }
}
