package sayys.ccapi.mixin.height;

import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketRespawn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.network.CCAPINetwork;

/**
 * Sends the height of a dimension right before every packet that makes the client create a world
 * for it: joining the server and every respawn or dimension change, whichever code path or mod
 * triggers them.
 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServerHeightSync {
    @Shadow
    public abstract void sendPacket(Packet<?> packet);

    @Inject(method = "sendPacket", at = @At("HEAD"))
    private void ccapi$sendHeightFirst(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof SPacketJoinGame join) {
            this.sendPacket(
                CCAPINetwork.dimensionSettingsPacket(((IMixinSPacketJoinGame) join).ccapi$getDimension())
            );
        } else if (packet instanceof SPacketRespawn respawn) {
            this.sendPacket(
                CCAPINetwork.dimensionSettingsPacket(((IMixinSPacketRespawn) respawn).ccapi$getDimensionId())
            );
        }
    }
}
