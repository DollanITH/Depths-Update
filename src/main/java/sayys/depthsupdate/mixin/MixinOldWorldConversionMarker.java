package sayys.depthsupdate.mixin;

import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import sayys.depthsupdate.core.OldWorldConversionMarker;

@Mixin(Chunk.class)
public abstract class MixinOldWorldConversionMarker implements OldWorldConversionMarker {
    @Unique
    private boolean depthsupdate$oldWorldConverted;

    @Override
    public boolean depthsupdate$isConverted() {
        return this.depthsupdate$oldWorldConverted;
    }

    @Override
    public void depthsupdate$setConverted(boolean converted) {
        this.depthsupdate$oldWorldConverted = converted;
    }
}
