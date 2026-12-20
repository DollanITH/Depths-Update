package sayys.ccapi.mixin.compat.optifine;

import java.lang.reflect.Field;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.mixin.height.client.IMixinViewFrustum;
import sayys.ccapi.platform.compat.OptiFineCompatLog;
import sayys.ccapi.platform.height.HeightManager;

/**
 * OptiFine links each render chunk to its six neighbours once, within {@code y = 0..255}. After the vanilla frustum
 * places its render chunks, the links are set again within the frustum world's height, through the frustum's own
 * {@code getRenderChunk}. OptiFine's fields are read by reflection, logged once if missing.
 */
@Mixin(ViewFrustum.class)
public abstract class MixinOptiFineViewFrustum {
    @Shadow
    @Final
    protected World world;

    @Shadow
    public RenderChunk[] renderChunks;

    @Unique
    private static Field ccapi$neighboursField;

    @Unique
    private static Field ccapi$neighboursValidField;

    @Unique
    private static Field ccapi$offset16Field;

    @Unique
    private static Field ccapi$neighboursUpdatedField;

    @Unique
    private static Field ccapi$offset16UpdatedField;

    @Unique
    private static boolean ccapi$reflectionFailed = false;

    @Unique
    private static void ccapi$initReflection() {
        if (ccapi$neighboursField != null || ccapi$reflectionFailed)
            return;

        try {
            ccapi$neighboursField = RenderChunk.class.getDeclaredField("renderChunkNeighbours");
            ccapi$neighboursField.setAccessible(true);

            ccapi$neighboursValidField = RenderChunk.class.getDeclaredField("renderChunkNeighboursValid");
            ccapi$neighboursValidField.setAccessible(true);

            ccapi$offset16Field = RenderChunk.class.getDeclaredField("renderChunksOfset16");
            ccapi$offset16Field.setAccessible(true);

            ccapi$neighboursUpdatedField = RenderChunk.class.getDeclaredField("renderChunkNeighboursUpated");
            ccapi$neighboursUpdatedField.setAccessible(true);

            ccapi$offset16UpdatedField = RenderChunk.class.getDeclaredField("renderChunksOffset16Updated");
            ccapi$offset16UpdatedField.setAccessible(true);

        } catch (NoSuchFieldException e) {
            ccapi$reflectionFailed = true;
            OptiFineCompatLog.once("ViewFrustum neighbour fields", e);
        }
    }

    @Inject(method = "updateChunkPositions", at = @At("TAIL"))
    private void ccapi$fixNeighbourLinks(double viewEntityX, double viewEntityZ, CallbackInfo ci) {
        ccapi$initReflection();

        if (ccapi$reflectionFailed)
            return;

        HeightContext heightContext = HeightManager.get(this.world);
        ViewFrustum self = (ViewFrustum) (Object) this;

        for (RenderChunk renderChunk : this.renderChunks) {
            if (renderChunk == null)
                continue;

            try {
                RenderChunk[] neighbours = (RenderChunk[]) ccapi$neighboursField.get(renderChunk);
                RenderChunk[] neighboursValid = (RenderChunk[]) ccapi$neighboursValidField.get(renderChunk);
                RenderChunk[] offset16 = (RenderChunk[]) ccapi$offset16Field.get(renderChunk);

                for (EnumFacing facing : EnumFacing.VALUES) {
                    BlockPos neighbourPos = renderChunk.getPosition().offset(facing, SectionPos.SECTION_SIZE);
                    int y = neighbourPos.getY();

                    RenderChunk neighbour = null;

                    if (y >= heightContext.minY() && y < heightContext.topY()) {
                        neighbour = ((IMixinViewFrustum) self).invokeGetRenderChunk(neighbourPos);
                    }

                    int idx = facing.getIndex();

                    if (neighbours != null)
                        neighbours[idx] = neighbour;

                    if (neighboursValid != null)
                        neighboursValid[idx] = neighbour;

                    if (offset16 != null)
                        offset16[idx] = neighbour;
                }

                ccapi$neighboursUpdatedField.setBoolean(renderChunk, true);
                ccapi$offset16UpdatedField.setBoolean(renderChunk, true);
            } catch (Exception e) {
                OptiFineCompatLog.once("ViewFrustum neighbour linking", e);
            }
        }
    }
}
