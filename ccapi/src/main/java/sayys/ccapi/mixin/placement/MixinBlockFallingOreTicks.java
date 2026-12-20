package sayys.ccapi.mixin.placement;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.placement.OreFalls;

/** Falling blocks that ore features place on solid ground book no block tick ({@code OreFalls}). */
@Mixin(BlockFalling.class)
public abstract class MixinBlockFallingOreTicks {
    @WrapOperation(
        method = "onBlockAdded",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;scheduleUpdate(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;I)V"
        )
    )
    private void ccapi$skipSettledOreTick(
        World world,
        BlockPos pos,
        Block block,
        int delay,
        Operation<Void> original
    ) {
        if (!OreFalls.settled(world, pos)) {
            original.call(world, pos, block, delay);
        }
    }
}
