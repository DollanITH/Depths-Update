package sayys.ccapi.mixin.compat.optifine;

import java.lang.reflect.Field;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.compat.OptiFineCompatLog;

/**
 * OptiFine caches the neighbours of each render chunk and marks them as found. When the vanilla frustum moves a render
 * chunk, its marks are cleared, so that OptiFine does not keep neighbours from before the move; the neighbours
 * themselves come from {@link MixinOptiFineViewFrustum}. The fields are OptiFine's own and read by reflection, logged
 * once if missing.
 */
@Mixin(RenderChunk.class)
public class MixinOptiFineRenderChunk {
    @Unique
    private static Field ccapi$neighboursUpdatedField;

    @Unique
    private static Field ccapi$offset16UpdatedField;

    @Unique
    private static boolean ccapi$reflectionInitialized = false;

    @Unique
    private static boolean ccapi$reflectionFailed = false;

    @Unique
    private static void ccapi$initReflection() {
        if (ccapi$reflectionInitialized)
            return;

        ccapi$reflectionInitialized = true;

        try {
            ccapi$neighboursUpdatedField = RenderChunk.class.getDeclaredField("renderChunkNeighboursUpated");
            ccapi$neighboursUpdatedField.setAccessible(true);

            ccapi$offset16UpdatedField = RenderChunk.class.getDeclaredField("renderChunksOffset16Updated");
            ccapi$offset16UpdatedField.setAccessible(true);
        } catch (NoSuchFieldException e) {
            ccapi$reflectionFailed = true;
            OptiFineCompatLog.once("RenderChunk neighbour fields", e);
        }
    }

    @Inject(method = "setPosition", at = @At("TAIL"))
    private void ccapi$resetNeighbourFlags(int x, int y, int z, CallbackInfo ci) {
        if (ccapi$reflectionFailed)
            return;

        ccapi$initReflection();

        if (ccapi$reflectionFailed)
            return;

        try {
            ccapi$neighboursUpdatedField.setBoolean(this, false);
            ccapi$offset16UpdatedField.setBoolean(this, false);
        } catch (Exception e) {
            OptiFineCompatLog.once("RenderChunk neighbour reset", e);
        }
    }
}
