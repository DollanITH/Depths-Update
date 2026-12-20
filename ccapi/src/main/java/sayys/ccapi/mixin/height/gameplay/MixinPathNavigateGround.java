package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Ground navigation finds the ground under a target down to the bottom of the world.
 */
@Mixin(PathNavigateGround.class)
public abstract class MixinPathNavigateGround extends PathNavigate {
    private MixinPathNavigateGround(EntityLiving entity, World world) {
        super(entity, world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "getPathToPos", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$groundSearchFloor(int original) {
        return HeightManager.getMinY(this.world);
    }
}
