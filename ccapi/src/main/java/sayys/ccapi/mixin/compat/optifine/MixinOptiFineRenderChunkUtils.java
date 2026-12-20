package sayys.ccapi.mixin.compat.optifine;

import java.lang.reflect.Method;

import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import sayys.ccapi.platform.compat.OptiFineCompatLog;
import sayys.ccapi.platform.height.HeightManager;

/**
 * OptiFine's {@code RenderChunkUtils#getCountBlocks} reads the section of a render chunk at its section Y, which
 * indexes past the section array below {@code y = 0}; replaced by a lookup at the storage index. OptiFine is closed
 * source and its members are reached by reflection, so this stays an {@code @Overwrite}: a patch could not be checked
 * against its bytecode.
 */
@Pseudo
@Mixin(targets = "net.optifine.util.RenderChunkUtils", remap = false)
public class MixinOptiFineRenderChunkUtils {
    @Unique
    private static Method ccapi$getChunkMethod;

    @Unique
    private static Method ccapi$getBlockRefCountMethod;

    @Unique
    private static boolean ccapi$reflectionInitialized = false;

    @Unique
    private static void ccapi$initReflection() {
        if (ccapi$reflectionInitialized)
            return;

        ccapi$reflectionInitialized = true;

        try {
            ccapi$getChunkMethod = RenderChunk.class.getDeclaredMethod("getChunk");
            ccapi$getChunkMethod.setAccessible(true);

            ccapi$getBlockRefCountMethod = ExtendedBlockStorage.class.getDeclaredMethod("getBlockRefCount");
            ccapi$getBlockRefCountMethod.setAccessible(true);
        } catch (Exception e) {
            OptiFineCompatLog.once("RenderChunkUtils reflection setup", e);
        }
    }

    /**
     * @author sayys
     * @reason Fix ArrayIndexOutOfBoundsException by correctly mapping Y coords to storage array indices.
     */
    @Overwrite
    public static int getCountBlocks(RenderChunk renderChunk) {
        ccapi$initReflection();

        try {
            Chunk chunk = (Chunk) ccapi$getChunkMethod.invoke(renderChunk);

            if (chunk == null)
                return 0;

            ExtendedBlockStorage[] storages = chunk.getBlockStorageArray();

            if (storages == null)
                return 0;

            int y = renderChunk.getPosition().getY();
            int index = HeightManager.get(chunk.getWorld()).toStorageIndex(y);

            if (index >= 0 && index < storages.length) {
                ExtendedBlockStorage ebs = storages[index];

                if (ebs != null) {
                    return (int) ccapi$getBlockRefCountMethod.invoke(ebs);
                }
            }
        } catch (Exception e) {
            OptiFineCompatLog.once("RenderChunkUtils block count", e);
        }

        return 0;
    }
}
