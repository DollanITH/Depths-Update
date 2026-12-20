package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Reads chunk packets, whose loop index is a wire bit, into the client's own section order.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkClient {
    @Shadow
    @Final
    private World world;

    /**
     * Every {@code storageArrays} access in {@code read} is indexed by the wire bit; maps it to the
     * storage index of the same section. All five accesses (three reads, two writes) must be mapped,
     * a partly mapped loop would mix sections.
     */
    @Definition(
        id = "storageArrays",
        field = "Lnet/minecraft/world/chunk/Chunk;storageArrays:[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"
    )
    @Expression({"this.storageArrays[@(?)]", "this.storageArrays[@(?)] = ?"})
    @ModifyExpressionValue(method = "read", at = @At("MIXINEXTRAS:EXPRESSION"), require = 5, allow = 5)
    private int ccapi$wireBitToStorageIndex(int bit) {
        HeightContext height = HeightManager.get(this.world);

        return height.isExtended() && !height.isWireIdentity() ? height.storageIndexOfWireBit(bit) : bit;
    }

    /**
     * Vanilla creates missing sections at {@code bit << 4}, which only equals the section's Y for
     * {@code 0..255}; derives the real Y from the wire bit.
     */
    @ModifyArg(
        method = "read",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;<init>(IZ)V"),
        index = 0
    )
    private int ccapi$sectionBaseY(int bitTimes16) {
        HeightContext height = HeightManager.get(this.world);

        if (!height.isExtended()) {
            return bitTimes16;
        }

        int sectionY = height.sectionYOfWireBit(SectionPos.blockToSectionCoord(bitTimes16));

        return sectionY == Integer.MIN_VALUE ? bitTimes16 : SectionPos.sectionToBlockCoord(sectionY);
    }
}
