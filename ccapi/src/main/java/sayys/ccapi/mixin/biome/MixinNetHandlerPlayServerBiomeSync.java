package sayys.ccapi.mixin.biome;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketRespawn;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.network.CCAPINetwork;

/**
 * Sends the 3D biome state of a dimension right before the packet that makes the client create its world, and
 * the quart biomes of a chunk right after its full chunk data, in a message of its own so that changes other
 * mods make to chunk packets cannot shift them.
 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServerBiomeSync {
    @Shadow
    public EntityPlayerMP player;

    @Shadow
    public abstract void sendPacket(Packet<?> packet);

    @Inject(method = "sendPacket", at = @At("HEAD"))
    private void ccapi$sendBiomesFirst(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof SPacketJoinGame join) {
            this.sendPacket(
                CCAPINetwork.biomeSettingsPacket(((IMixinBiomeJoinGame) join).ccapi$getBiomeDimension())
            );
        } else if (packet instanceof SPacketRespawn respawn) {
            this.sendPacket(
                CCAPINetwork.biomeSettingsPacket(((IMixinBiomeRespawn) respawn).ccapi$getBiomeDimension())
            );
        }
    }

    @Inject(method = "sendPacket", at = @At("TAIL"))
    private void ccapi$sendQuartsAfterChunk(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof SPacketChunkData data
            && ((IMixinBiomeChunkData) data).ccapi$isBiomeFullChunk()
            && WorldBiomes.isEnabled(this.player.world)) {
            IMixinBiomeChunkData chunkData = (IMixinBiomeChunkData) data;
            Chunk chunk = this.player.getServerWorld()
                .getChunkProvider()
                .getLoadedChunk(chunkData.ccapi$getBiomeChunkX(), chunkData.ccapi$getBiomeChunkZ());

            if (chunk != null) {
                this.sendPacket(CCAPINetwork.chunkBiomesPacket(chunk));
            }
        }
    }
}
