package sayys.ccapi.mixin.height.gameplay;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Saves and unloads the scheduled block ticks of the whole chunk height. Vanilla collects them in a
 * box from {@code y = 0} to {@code 256}, so fluid and block updates scheduled outside it were lost
 * when their chunk was saved.
 */
@Mixin(WorldServer.class)
public abstract class MixinWorldServerTicks {
    @ModifyArg(
        method = "getPendingBlockUpdates(Lnet/minecraft/world/chunk/Chunk;Z)Ljava/util/List;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/structure/StructureBoundingBox;<init>(IIIIII)V"),
        index = 1
    )
    private int ccapi$ticksMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @ModifyArg(
        method = "getPendingBlockUpdates(Lnet/minecraft/world/chunk/Chunk;Z)Ljava/util/List;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/structure/StructureBoundingBox;<init>(IIIIII)V"),
        index = 4
    )
    private int ccapi$ticksTopY(int original) {
        return HeightManager.getTopY((World) (Object) this);
    }
}
