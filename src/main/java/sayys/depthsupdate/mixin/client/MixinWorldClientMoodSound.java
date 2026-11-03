package sayys.depthsupdate.mixin.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import sayys.depthsupdate.core.HeightContext;
import sayys.depthsupdate.core.HeightManager;

/**
 * Kept separate so Nether API can replace vanilla ambience without disabling
 * the chunk render bounds in {@link MixinWorldClient}.
 */
@Mixin(WorldClient.class)
public class MixinWorldClientMoodSound {
    @ModifyArg(
            method="playMoodSoundAndCheckLight(IILnet/minecraft/world/chunk/Chunk;)V",
            at=@At(
                    value="INVOKE",
                    target="Lnet/minecraft/util/math/BlockPos;<init>(III)V"
            ),
            index=1,
            require=0
    )
    private int depthsupdate$scaleMoodSoundY(int originalY) {
        World self = (World) (Object) this;

        if (!HeightManager.isExtended(self)) {
            return originalY;
        }

        HeightContext heightContext = HeightManager.get(self);

        return heightContext.minY() + (int) ((long) originalY * heightContext.totalHeight() / 256);
    }
}