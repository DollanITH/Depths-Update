package sayys.ccapi.mixin.generation;

import java.util.Random;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.platform.underground.VanillaNumbers;

/**
 * Lakes, lava lakes and dungeons of vanilla's Overworld generator with the numbers and heights of the world's
 * policy. With every setting at its default, vanilla's numbers and random draws are unchanged.
 */
@Mixin(ChunkGeneratorOverworld.class)
public abstract class MixinChunkGeneratorOverworldNumbers {
    /** The {@code + 8} of vanilla's lava lake height: the smallest bound of its inner draw. */
    @Unique
    private static final int ccapi$LAVA_LAKE_MIN_RANGE = 8;

    @Shadow
    private World world;

    @WrapOperation(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/ChunkGeneratorSettings$Factory;build()Lnet/minecraft/world/gen/ChunkGeneratorSettings;"
        )
    )
    private ChunkGeneratorSettings ccapi$policyNumbers(
        ChunkGeneratorSettings.Factory factory,
        Operation<ChunkGeneratorSettings> original,
        @Local(argsOnly = true) World world
    ) {
        VanillaNumbers.apply(factory, world);

        return original.call(factory);
    }

    /** The water lake's {@code nextInt(256)}, the one between its chance and the lava lakes' switch. */
    @Definition(id = "nextInt", method = "Ljava/util/Random;nextInt(I)I")
    @Expression("?.nextInt(256)")
    @WrapOperation(
        method = "populate",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        slice = @Slice(
            from = @At(value = "FIELD", target = "Lnet/minecraft/world/gen/ChunkGeneratorSettings;waterLakeChance:I"),
            to = @At(value = "FIELD", target = "Lnet/minecraft/world/gen/ChunkGeneratorSettings;useLavaLakes:Z")
        ),
        allow = 1
    )
    private int ccapi$lakeHeight(Random random, int bound, Operation<Integer> original) {
        int[] heights = VanillaNumbers.heights(this.world, PolicyKeys.LAKES_MIN_Y, PolicyKeys.LAKES_MAX_Y, 0);

        return heights == null ? original.call(random, bound) : original.call(random, heights[1]) + heights[0];
    }

    @Definition(id = "nextInt", method = "Ljava/util/Random;nextInt(I)I")
    @Expression("?.nextInt(248)")
    @WrapOperation(method = "populate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$lavaLakeHeightRange(Random random, int bound, Operation<Integer> original) {
        int[] heights = VanillaNumbers.heights(
            this.world,
            PolicyKeys.LAVA_LAKES_MIN_Y,
            PolicyKeys.LAVA_LAKES_MAX_Y,
            ccapi$LAVA_LAKE_MIN_RANGE
        );

        return heights == null
            ? original.call(random, bound)
            : original.call(random, heights[1] - ccapi$LAVA_LAKE_MIN_RANGE);
    }

    @Definition(id = "nextInt", method = "Ljava/util/Random;nextInt(I)I")
    @Expression("?.nextInt(?.nextInt(248) + 8)")
    @ModifyExpressionValue(method = "populate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$lavaLakeHeight(int height) {
        int[] heights = VanillaNumbers.heights(
            this.world,
            PolicyKeys.LAVA_LAKES_MIN_Y,
            PolicyKeys.LAVA_LAKES_MAX_Y,
            ccapi$LAVA_LAKE_MIN_RANGE
        );

        return heights == null ? height : height + heights[0];
    }

    @Definition(id = "lavaLakeChance", field = "Lnet/minecraft/world/gen/ChunkGeneratorSettings;lavaLakeChance:I")
    @Expression("?.lavaLakeChance / 8")
    @ModifyExpressionValue(method = "populate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$lavaLakeSurfaceChance(int chance) {
        return VanillaNumbers.lavaLakeSurfaceChance(this.world, chance);
    }

    /** The dungeons' {@code nextInt(256)}, the one after their chance. */
    @Definition(id = "nextInt", method = "Ljava/util/Random;nextInt(I)I")
    @Expression("?.nextInt(256)")
    @WrapOperation(
        method = "populate",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        slice = @Slice(
            from = @At(value = "FIELD", target = "Lnet/minecraft/world/gen/ChunkGeneratorSettings;dungeonChance:I")
        ),
        allow = 1
    )
    private int ccapi$dungeonHeight(Random random, int bound, Operation<Integer> original) {
        int[] heights = VanillaNumbers.heights(this.world, PolicyKeys.DUNGEONS_MIN_Y, PolicyKeys.DUNGEONS_MAX_Y, 0);

        return heights == null ? original.call(random, bound) : original.call(random, heights[1]) + heights[0];
    }
}
