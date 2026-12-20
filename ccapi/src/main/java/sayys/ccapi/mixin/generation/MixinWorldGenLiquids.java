package sayys.ccapi.mixin.generation;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.gen.feature.WorldGenLiquids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.api.generation.BaseStone;

/**
 * Springs form in base stone, not only in stone, as modern vanilla's springs also form in deepslate and tuff. Without
 * registered base stone, nothing changes: base stone is then stone.
 */
@Mixin(WorldGenLiquids.class)
public abstract class MixinWorldGenLiquids {
    /**
     * The seven {@code state.getBlock() == Blocks.STONE} tests of {@code generate}, for the rock above, below, at and
     * beside the spring: base stone counts as stone. The {@code getBlock()} of the air test is not one of them.
     */
    @Definition(
        id = "getBlock",
        method = "Lnet/minecraft/block/state/IBlockState;getBlock()Lnet/minecraft/block/Block;"
    )
    @Definition(id = "STONE", field = "Lnet/minecraft/init/Blocks;STONE:Lnet/minecraft/block/Block;")
    @Expression("@(?.getBlock()) == STONE")
    @WrapOperation(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"), require = 7, allow = 7)
    private Block ccapi$baseStoneAsStone(IBlockState state, Operation<Block> original) {
        return BaseStone.test(state) ? Blocks.STONE : original.call(state);
    }
}
