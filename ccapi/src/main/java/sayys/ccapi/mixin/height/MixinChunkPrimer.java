package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.chunk.ChunkPrimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.world.PrimerGround;

/**
 * The generation buffer covers every height a world can have: its arrays are sized and indexed by the primer geometry,
 * which grows to the tallest height in use, and the ground search walks it from its top to its bottom. In a world of
 * vanilla height the geometry is vanilla's, and all three are the identity. The marks of generation steps and the
 * bedrock filter are the {@code generation} module's, in {@code MixinChunkPrimerGeneration}.
 *
 * <p>The index and the ground search are replacements, as {@code @WrapMethod}s. Priority 2000 applies this Mixin after
 * other mods' {@code ChunkPrimer} Mixins at the default 1000, such as RoughlyEnoughIDs', whose own array
 * {@code MixinReidChunkPrimer} widens afterwards.</p>
 */
@Mixin(value = ChunkPrimer.class, priority = 2000)
public abstract class MixinChunkPrimer {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 65536))
    private int ccapi$expandDataArrays(int original) {
        return HeightManager.primerGeometry().arraySize();
    }

    @WrapMethod(method = "getBlockIndex")
    private static int ccapi$getBlockIndex(int x, int y, int z, Operation<Integer> original) {
        return HeightManager.primerGeometry().index(x, y, z);
    }

    @WrapMethod(method = "findGroundBlockIdx")
    private int ccapi$findGroundBlockIdx(int x, int z, Operation<Integer> original) {
        return PrimerGround.find((ChunkPrimer) (Object) this, HeightManager.primerGeometry(), x, z);
    }
}
