package sayys.ccapi.mixin.placement;

import com.google.common.base.Predicate;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenMinable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.placement.HostStoneVeins;

/**
 * Ore veins of vanilla and other mods that replace stone also replace registered host stones, placing the host's
 * variant of their ore.
 */
@Mixin(WorldGenMinable.class)
public abstract class MixinWorldGenMinableHostStones {
    @Shadow
    @Final
    private IBlockState oreBlock;

    @WrapOperation(
        method = "generate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;isReplaceableOreGen(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lcom/google/common/base/Predicate;)Z",
            remap = false
        )
    )
    private boolean ccapi$placeInHostStones(
        Block block,
        IBlockState state,
        IBlockAccess access,
        BlockPos pos,
        Predicate<IBlockState> target,
        Operation<Boolean> original
    ) {
        boolean replaceable = original.call(block, state, access, pos, target);

        return access instanceof World world
            ? HostStoneVeins.place(world, pos, state, this.oreBlock, target, replaceable)
            : replaceable;
    }
}
