package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.biome.ChunkBiomeNbt;

/**
 * Saves the quart biomes with their chunk and restores them, upgrading chunks saved with 2D biomes only.
 */
@Mixin(AnvilChunkLoader.class)
public abstract class MixinAnvilChunkLoaderBiomes {
    @Inject(method = "writeChunkToNBT", at = @At("TAIL"))
    private void ccapi$writeBiomes(Chunk chunk, World world, NBTTagCompound level, CallbackInfo ci) {
        ChunkBiomeNbt.write(chunk, level);
    }

    @ModifyReturnValue(method = "readChunkFromNBT", at = @At("RETURN"))
    private Chunk ccapi$readBiomes(Chunk chunk, @Local(argsOnly = true) NBTTagCompound level) {
        ChunkBiomeNbt.read(chunk, level);

        return chunk;
    }
}
