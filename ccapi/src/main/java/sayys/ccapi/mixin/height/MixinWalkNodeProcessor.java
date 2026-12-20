package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.NodeProcessor;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Walking paths over the extended height: the start node's ground, the safe point's floor and the ground below open
 * nodes reach down to the bottom of the world instead of {@code y = 0}.
 */
@Mixin(WalkNodeProcessor.class)
public abstract class MixinWalkNodeProcessor extends NodeProcessor {
    @Shadow(remap = false)
    protected EntityLiving currentEntity;

    @Unique
    private int ccapi$minY() {
        EntityLiving pathing = this.currentEntity != null ? this.currentEntity : this.entity;

        return pathing != null ? HeightManager.getMinY(pathing.world) : 0;
    }

    @Unique
    private int ccapi$minY(IBlockAccess blockaccessIn) {
        EntityLiving pathing = this.currentEntity != null ? this.currentEntity : this.entity;

        if (pathing != null) {
            return HeightManager.getMinY(pathing.world);
        }

        return blockaccessIn instanceof World world ? HeightManager.getMinY(world) : 0;
    }

    /**
     * {@code blockpos.getY() > 0} of {@code getStart}: an entity in the air looks for the ground below it down to the
     * bottom of the world.
     */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "getStart", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$startGroundMinY(int original) {
        return ccapi$minY();
    }

    /** {@code y > 0} of the fall search of {@code getSafePoint}, after its collision test: the world's bottom. */
    @ModifyConstant(
        method = "getSafePoint",
        constant = @Constant(intValue = 0, expandZeroConditions = Constant.Condition.GREATER_THAN_ZERO),
        slice = @Slice(
            from = @At(
                value = "INVOKE",
                target = "Lnet/minecraft/world/World;collidesWithAnyBlock(Lnet/minecraft/util/math/AxisAlignedBB;)Z"
            )
        )
    )
    private int ccapi$safePointFloor(int original) {
        return ccapi$minY();
    }

    /**
     * {@code y >= 1} of {@code getPathNodeType}: an open node takes its type from the block below it down to the bottom
     * of the world instead of {@code y = 1}, so that mobs below {@code y = 0} find walkable ground.
     */
    @Expression("? >= @(1)")
    @ModifyExpressionValue(
        method = "getPathNodeType(Lnet/minecraft/world/IBlockAccess;III)Lnet/minecraft/pathfinding/PathNodeType;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$groundBelowMinY(int original, @Local(argsOnly = true) IBlockAccess blockaccessIn) {
        return ccapi$minY(blockaccessIn) + 1;
    }
}
