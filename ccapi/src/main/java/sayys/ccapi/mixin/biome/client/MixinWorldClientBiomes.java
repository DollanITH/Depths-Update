package sayys.ccapi.mixin.biome.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.biome.BiomeState;
import sayys.ccapi.platform.network.ClientBiomes;

/**
 * Attaches the 3D biome state the server sent for this dimension right after the {@code World} constructor,
 * before the first chunk arrives. Without a message the world keeps 2D biomes.
 */
@Mixin(WorldClient.class)
public abstract class MixinWorldClientBiomes {
    @Inject(
        method = "<init>",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;connection:Lnet/minecraft/client/network/NetHandlerPlayClient;",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void ccapi$attachReceivedBiomes(
        NetHandlerPlayClient netHandler,
        WorldSettings settings,
        int dimension,
        EnumDifficulty difficulty,
        Profiler profiler,
        CallbackInfo ci
    ) {
        if (this instanceof BiomeState state) {
            ClientBiomes.get(dimension)
                .ifPresent(received -> state.ccapi$setBiomes3d(received.enabled(), received.zoomSeed()));
        }
    }
}
