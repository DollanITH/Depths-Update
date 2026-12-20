package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.HeightContextHolder;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.network.ClientDimensions;

/**
 * Client worlds take the height the server sent for their dimension when they are created, redraw the whole world height
 * when a chunk is prepared, and play ambient cave sounds over the whole height.
 */
@Mixin(WorldClient.class)
public class MixinWorldClient {
    /**
     * Attaches the height the server sent for this dimension right after the {@code World}
     * constructor, before the client chunk provider creates its first chunk. Without a message, as
     * from a server that does not extend the dimension, the world stays vanilla.
     */
    @Inject(
        method = "<init>",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;connection:Lnet/minecraft/client/network/NetHandlerPlayClient;",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void ccapi$attachReceivedHeight(
        NetHandlerPlayClient netHandler,
        WorldSettings settings,
        int dimension,
        EnumDifficulty difficulty,
        Profiler profiler,
        CallbackInfo ci
    ) {
        if (this instanceof HeightContextHolder holder) {
            ClientDimensions.get(dimension)
                .ifPresent(received -> holder.ccapi$setHeightContext(received.context(), received.extended()));
        }
    }

    @ModifyArg(
        method = "doPreChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;markBlockRangeForRenderUpdate(IIIIII)V"
        ),
        index = 1
    )
    private int ccapi$modifyPreChunkMinY(int minY) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @ModifyArg(
        method = "doPreChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;markBlockRangeForRenderUpdate(IIIIII)V"
        ),
        index = 4
    )
    private int ccapi$modifyPreChunkMaxY(int maxY) {
        return HeightManager.getTopY((World) (Object) this);
    }

    /**
     * Spreads the random Y of ambient cave sounds over the whole height instead of {@code 0..255}.
     *
     * <p>Targets the expression vanilla computes the Y with, not a local variable, and is optional:
     * if another mod rewrites this method, the sounds keep their vanilla heights instead of the game
     * failing to start.</p>
     */
    @Expression("? >> 16 & 255")
    @ModifyExpressionValue(method = "playMoodSoundAndCheckLight", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
    private int ccapi$scaleMoodSoundY(int originalY) {
        World self = (World) (Object) this;

        if (!HeightManager.isExtended(self)) {
            return originalY;
        }

        HeightContext heightContext = HeightManager.get(self);

        return heightContext.minY() + (int) ((long) originalY * heightContext.height() / HeightLayout.VANILLA.height());
    }
}
