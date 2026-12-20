package sayys.ccapi.mixin.height.mod.reid;

import net.minecraft.world.chunk.ChunkPrimer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.height.HeightManager;

/**
 * RoughlyEnoughIDs stores the block states of a {@link ChunkPrimer} in its own {@code int[65536]}, created by a
 * field initialiser its Mixin merges into the constructor. Injectors do not reach code other Mixins merge, so
 * {@code MixinChunkPrimer} cannot widen it; the array is replaced after construction, sized like the primer's own.
 * Applied after RoughlyEnoughIDs' Mixin, which adds the field.
 */
@Mixin(value = ChunkPrimer.class, priority = 2000)
public abstract class MixinReidChunkPrimer {
    /** Added by RoughlyEnoughIDs' Mixin, so the annotation processor does not see it in the target. */
    @SuppressWarnings("target")
    @Shadow(remap = false)
    @Final
    @Mutable
    private int[] intData;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ccapi$expandIntData(CallbackInfo ci) {
        int size = HeightManager.primerGeometry().arraySize();

        if (this.intData.length != size) {
            this.intData = new int[size];
        }
    }
}
