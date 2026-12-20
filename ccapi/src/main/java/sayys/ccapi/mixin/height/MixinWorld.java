package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.HeightContextHolder;

/**
 * The height of a world and its bounds: carries the {@link HeightContext} the world resolves when it is constructed,
 * and moves 1.12.2's bounds {@code 0} and {@code 256} of {@code isOutsideBuildHeight} and {@code isAreaLoaded} to the
 * world's own, as 26.4 checks {@code LevelHeightAccessor#isOutsideBuildHeight}. Worlds of vanilla height have the bounds
 * {@code 0} and {@code 256}, so they keep vanilla's answers.
 *
 * <p>Required by extended heights. Light lives in {@code MixinWorldLight}, the top solid block in
 * {@code MixinWorldSurface}.</p>
 */
@Mixin(World.class)
public abstract class MixinWorld implements HeightContextHolder {
    /**
     * Caps synchronous neighbour cascades during extended-world population. Waterlogged schedules another liquid tick
     * from its World.neighborChanged tail hook; with vanilla's immediate-update flag set, that tick re-enters this
     * method before Chunk.setBlockState's onBlockAdded guard can bound the cascade.
     */
    @Unique
    private static final ThreadLocal<Integer> ccapi$immediateNeighborDepth = ThreadLocal.withInitial(() -> 0);

    @Unique
    private static final int ccapi$MAX_IMMEDIATE_NEIGHBOR_DEPTH = 16;

    @Unique
    private HeightContext ccapi$heightContext = HeightContext.VANILLA;

    @Unique
    private boolean ccapi$heightExtended;

    @Override
    public HeightContext ccapi$heightContext() {
        return this.ccapi$heightContext;
    }

    @Override
    public boolean ccapi$isHeightExtended() {
        return this.ccapi$heightExtended;
    }

    @Override
    public void ccapi$setHeightContext(HeightContext context, boolean extended) {
        this.ccapi$heightContext = context;
        this.ccapi$heightExtended = extended;
    }

    /** Queue deep immediate neighbour-triggered ticks so liquid flow resumes on a later server tick. */
    @WrapMethod(method = "neighborChanged")
    private void ccapi$boundImmediateNeighborTicks(
        BlockPos pos,
        Block changedBlock,
        BlockPos changedPos,
        Operation<Void> original
    ) {
        if (!this.ccapi$heightExtended) {
            original.call(pos, changedBlock, changedPos);

            return;
        }

        int depth = ccapi$immediateNeighborDepth.get();
        IMixinWorldTicks ticks = (IMixinWorldTicks) (Object) this;
        boolean immediate = ticks.ccapi$isScheduledUpdatesImmediate();
        boolean queue = depth >= ccapi$MAX_IMMEDIATE_NEIGHBOR_DEPTH && immediate;
        ccapi$immediateNeighborDepth.set(depth + 1);

        if (queue) {
            ticks.ccapi$setScheduledUpdatesImmediate(false);
        }

        try {
            original.call(pos, changedBlock, changedPos);
        } finally {
            ccapi$immediateNeighborDepth.set(depth);

            if (queue) {
                ticks.ccapi$setScheduledUpdatesImmediate(immediate);
            }
        }
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "isOutsideBuildHeight", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$buildMinY(int original) {
        return this.ccapi$heightContext.minY();
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(method = "isOutsideBuildHeight", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$buildTopY(int original) {
        return this.ccapi$heightContext.topY();
    }

    /** {@code yEnd >= 0}: the area reaches into the world from below. */
    @Expression("? >= @(0)")
    @ModifyExpressionValue(method = "isAreaLoaded(IIIIIIZ)Z", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$areaMinY(int original) {
        return this.ccapi$heightContext.minY();
    }

    /** {@code yStart < 256}: the area reaches into the world from above. */
    @Expression("? < @(256)")
    @ModifyExpressionValue(method = "isAreaLoaded(IIIIIIZ)Z", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$areaTopY(int original) {
        return this.ccapi$heightContext.topY();
    }
}
