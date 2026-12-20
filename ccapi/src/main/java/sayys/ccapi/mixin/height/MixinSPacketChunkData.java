package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Chunk packets over the extended height. Each injector reads the chunk from the packet constructor's argument or the
 * method's own; the wire keeps its legacy section order.
 */
@Mixin(SPacketChunkData.class)
public class MixinSPacketChunkData {
    /**
     * Partial updates include the tile entities of the changed sections, tested as
     * {@code changedSectionFilter & 1 << (y >> 4)}. The filter holds wire bits, so the section Y
     * of a tile entity is mapped to its wire bit; outside {@code 0..255} the raw section Y would
     * test an unrelated bit.
     */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >> 4")
    @ModifyExpressionValue(method = "<init>(Lnet/minecraft/world/chunk/Chunk;I)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$tileEntityWireBit(int sectionY, @Local(argsOnly = true) Chunk chunkIn) {
        HeightContext heightContext = HeightManager.get(chunkIn.getWorld());
        int bit = heightContext.isExtended() ? heightContext.wireBit(sectionY) : -1;

        return bit >= 0 ? bit : sectionY;
    }

    /**
     * The packet loop iterates wire bits and reads the section at that position; maps the bit to
     * the storage index, so packets keep the legacy order whatever the chunk's storage order.
     *
     * <p>One injector per method: a shared injector would satisfy {@code require} with a single
     * match, and a size pass left unmapped allocates a buffer the write pass overflows.</p>
     */
    @Definition(id = "sections", local = @Local(type = ExtendedBlockStorage[].class))
    @Expression("sections[@(?)]")
    @ModifyExpressionValue(method = "extractChunkData", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1)
    private int ccapi$writtenWireBitToStorageIndex(int bit, @Local(argsOnly = true) Chunk chunk) {
        return ccapi$storageIndexOfWireBit(chunk, bit);
    }

    /** The size pass of the same loop, mapped like {@link #ccapi$writtenWireBitToStorageIndex}. */
    @Definition(id = "sections", local = @Local(type = ExtendedBlockStorage[].class))
    @Expression("sections[@(?)]")
    @ModifyExpressionValue(method = "calculateChunkSize", at = @At("MIXINEXTRAS:EXPRESSION"), require = 1)
    private int ccapi$sizedWireBitToStorageIndex(int bit, @Local(argsOnly = true) Chunk chunk) {
        return ccapi$storageIndexOfWireBit(chunk, bit);
    }

    @Unique
    private static int ccapi$storageIndexOfWireBit(Chunk chunk, int bit) {
        HeightContext heightContext = HeightManager.get(chunk.getWorld());

        return heightContext.isExtended() && !heightContext.isWireIdentity()
            ? heightContext.storageIndexOfWireBit(bit)
            : bit;
    }

    /** {@code changedSectionFilter == 65535}, a full chunk: every section of the world on the wire. */
    @ModifyConstant(method = "<init>(Lnet/minecraft/world/chunk/Chunk;I)V", constant = @Constant(intValue = 65535))
    private int ccapi$fullChunkMask(int original, @Local(argsOnly = true) Chunk chunkIn) {
        HeightContext heightContext = HeightManager.get(chunkIn.getWorld());

        return heightContext.isExtended() ? heightContext.fullChunkSectionMask() : original;
    }
}
