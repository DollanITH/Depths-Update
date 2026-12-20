package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * The entity lists of chunks over the extended height: one per section, indexed like the block sections, so that
 * entities below {@code y = 0} and above {@code y = 255} are kept and found in their own section's list.
 *
 * <p>Vanilla's code runs unchanged: the section of an entity or a box is clamped to the world's sections instead of
 * {@code 0..entityLists.length - 1}, and stays a section Y, as {@code Entity#chunkCoordY} must be for {@code World}'s
 * comparison with {@code floor(posY / 16)}; only where it indexes {@code entityLists} does it become a storage index.
 * Without it, vanilla clamps such entities into the edge lists.</p>
 */
@Mixin(Chunk.class)
public abstract class MixinChunkEntities {
    @Shadow
    @Final
    private World world;

    @Unique
    private HeightContext ccapi$height() {
        return HeightManager.get(this.world);
    }

    /** {@code k < 0} of {@code addEntity}: sections from the bottom of the world. */
    @Expression("? < @(0)")
    @ModifyExpressionValue(method = "addEntity", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$entityMinSection(int original) {
        return this.ccapi$height().minSection();
    }

    /** {@code k = 0}, the only {@code 0} of {@code addEntity}: the lowest section. */
    @ModifyConstant(method = "addEntity", constant = @Constant(intValue = 0), allow = 1)
    private int ccapi$entityClampMinSection(int original) {
        return this.ccapi$height().minSection();
    }

    /** {@code k >= entityLists.length} and {@code k = entityLists.length - 1}: the top section bounds both. */
    @Definition(
        id = "entityLists",
        field = "Lnet/minecraft/world/chunk/Chunk;entityLists:[Lnet/minecraft/util/ClassInheritanceMultiMap;"
    )
    @Expression("this.entityLists.length")
    @ModifyExpressionValue(method = "addEntity", at = @At("MIXINEXTRAS:EXPRESSION"), require = 2, allow = 2)
    private int ccapi$entityAboveTopSection(int length) {
        HeightContext height = this.ccapi$height();

        return height.isExtended() ? height.maxSection() + 1 : length;
    }

    @Definition(
        id = "entityLists",
        field = "Lnet/minecraft/world/chunk/Chunk;entityLists:[Lnet/minecraft/util/ClassInheritanceMultiMap;"
    )
    @Expression("this.entityLists[@(?)]")
    @ModifyExpressionValue(method = "addEntity", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$entityList(int sectionY) {
        return this.ccapi$height().sectionToStorageIndex(sectionY);
    }

    /** Callers pass {@code Entity#chunkCoordY}, a section Y; maps it to the storage index of its list. */
    @ModifyVariable(method = "removeEntityAtIndex", at = @At("HEAD"), argsOnly = true)
    private int ccapi$removedList(int sectionY) {
        HeightContext height = this.ccapi$height();

        return height.isExtended() ? height.toStorageIndex(height.clampSectionY(sectionY) << 4) : sectionY;
    }

    /** Both clamps of the sections a box spans, in both lookups. */
    @WrapOperation(
        method = {"getEntitiesWithinAABBForEntity", "getEntitiesOfTypeWithinAABB"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;clamp(III)I"),
        require = 4,
        allow = 4
    )
    private int ccapi$boxSections(int section, int min, int max, Operation<Integer> original) {
        HeightContext height = this.ccapi$height();

        return height.isExtended()
            ? original.call(section, height.minSection(), height.maxSection())
            : original.call(section, min, max);
    }

    @Definition(
        id = "entityLists",
        field = "Lnet/minecraft/world/chunk/Chunk;entityLists:[Lnet/minecraft/util/ClassInheritanceMultiMap;"
    )
    @Expression("this.entityLists[@(?)]")
    @ModifyExpressionValue(
        method = {"getEntitiesWithinAABBForEntity", "getEntitiesOfTypeWithinAABB"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 3,
        allow = 3
    )
    private int ccapi$boxList(int sectionY) {
        return this.ccapi$height().sectionToStorageIndex(sectionY);
    }
}
