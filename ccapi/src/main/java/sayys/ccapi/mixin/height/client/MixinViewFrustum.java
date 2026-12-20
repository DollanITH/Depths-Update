package sayys.ccapi.mixin.height.client;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * The vanilla render frustum over the extended height: as many render chunks high as the world has sections, placed
 * from the bottom of the frustum's own world, with positions and block updates offset by the world's bottom.
 *
 * <p>Priority 1100 applies it after other mods' {@code ViewFrustum} Mixins at the default 1000, such as renderers that
 * reshape the frustum, so that the height offsets apply to their code too.</p>
 */
@Mixin(value = ViewFrustum.class, priority = 1100)
public abstract class MixinViewFrustum {
    @Shadow
    @Final
    protected World world;

    @Shadow
    protected int countChunksX;

    @Shadow
    protected int countChunksY;

    @Shadow
    protected int countChunksZ;

    @Shadow
    public RenderChunk[] renderChunks;

    @Shadow
    protected abstract int getBaseCoordinate(int viewCoord, int renderSize, int index);

    /** The height of this frustum's own world, which is not always the one the client shows. */
    @Unique
    private HeightContext ccapi$height() {
        return HeightManager.get(this.world);
    }

    @ModifyConstant(method = "setCountChunksXYZ", constant = @Constant(intValue = 16))
    private int ccapi$modifyCountChunksY(int original) {
        HeightContext heightContext = ccapi$height();

        return heightContext.isExtended() ? heightContext.totalStorageSections() : original;
    }

    @ModifyArg(
        method = "updateChunkPositions",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/RenderChunk;setPosition(III)V"),
        index = 1
    )
    private int ccapi$modifyChunkYPosition(int y) {
        HeightContext heightContext = ccapi$height();

        return heightContext.isExtended() ? y + heightContext.minY() : y;
    }

    /** {@code minY}, the second {@code int} argument of {@code markBlocksForUpdate}. */
    @ModifyVariable(method = "markBlocksForUpdate", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int ccapi$modifyMinY(int minY) {
        HeightContext heightContext = ccapi$height();

        return heightContext.isExtended() ? minY - heightContext.minY() : minY;
    }

    /** {@code maxY}, the fifth {@code int} argument: {@code (minX, minY, minZ, maxX, maxY, maxZ, ...)}. */
    @ModifyVariable(method = "markBlocksForUpdate", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private int ccapi$modifyMaxY(int maxY) {
        HeightContext heightContext = ccapi$height();

        return heightContext.isExtended() ? maxY - heightContext.minY() : maxY;
    }

    @ModifyVariable(method = "getRenderChunk", at = @At("HEAD"), argsOnly = true)
    private BlockPos ccapi$modifyPos(@NonNull BlockPos pos) {
        HeightContext heightContext = ccapi$height();

        return heightContext.isExtended() ? pos.up(-heightContext.minY()) : pos;
    }
}
