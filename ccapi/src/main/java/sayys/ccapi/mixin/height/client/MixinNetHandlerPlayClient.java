package sayys.ccapi.mixin.height.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.height.HeightManager;

/**
 * A chunk the client receives invalidates and redraws the blocks of the whole world height instead of {@code 0..256}.
 */
@Mixin(NetHandlerPlayClient.class)
public class MixinNetHandlerPlayClient {
    @Shadow
    private WorldClient world;

    @ModifyArg(
        method = "handleChunkData",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;invalidateBlockReceiveRegion(IIIIII)V"
        ),
        index = 1
    )
    private int ccapi$modifyInvalidateRegionMinY(int minY) {
        World world = this.world;

        return HeightManager.isExtended(world) ? HeightManager.getMinY(world) : minY;
    }

    @ModifyArg(
        method = "handleChunkData",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;invalidateBlockReceiveRegion(IIIIII)V"
        ),
        index = 4
    )
    private int ccapi$modifyInvalidateRegionMaxY(int maxY) {
        World world = this.world;

        return HeightManager.isExtended(world) ? HeightManager.getTopY(world) : maxY;
    }

    @ModifyArg(
        method = "handleChunkData",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;markBlockRangeForRenderUpdate(IIIIII)V"
        ),
        index = 1
    )
    private int ccapi$modifyMarkRenderMinY(int minY) {
        World world = this.world;

        return HeightManager.isExtended(world) ? HeightManager.getMinY(world) : minY;
    }

    @ModifyArg(
        method = "handleChunkData",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;markBlockRangeForRenderUpdate(IIIIII)V"
        ),
        index = 4
    )
    private int ccapi$modifyMarkRenderMaxY(int maxY) {
        World world = this.world;

        return HeightManager.isExtended(world) ? HeightManager.getTopY(world) : maxY;
    }
}
