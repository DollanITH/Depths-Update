package sayys.ccapi.mixin.generation;

import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorHell;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.core.BedrockFilter;
import sayys.ccapi.platform.generation.ChunkFacts;
import sayys.ccapi.platform.generation.ChunkSteps;
import sayys.ccapi.platform.underground.UndergroundManager;
import sayys.ccapi.platform.underground.VanillaBedrock;

/**
 * The bedrock floor and ceiling the policy asks for in vanilla's Nether generator, in place of vanilla's, which the
 * bedrock filter dropped while the surface was built. Floors of Nethers extended below {@code y = 0} are placed by
 * the depth fill instead.
 */
@Mixin(ChunkGeneratorHell.class)
public abstract class MixinChunkGeneratorHell {
    @Shadow
    @Final
    private World world;

    @Inject(method = "buildSurfaces", at = @At("RETURN"))
    private void ccapi$placeBedrock(int x, int z, ChunkPrimer primer, CallbackInfo ci) {
        // Nothing for subclasses, which are completed after they return their chunk.
        ChunkSteps.InNether steps = ChunkSteps.inVanillaNether(
            ChunkFacts.of(this.world, (IChunkGenerator) (Object) this)
        );
        UndergroundSettings underground = UndergroundManager.get(this.world);

        if (steps.placeFloor()) {
            VanillaBedrock.placeFloor(primer, this.world, x, z, underground.bedrockFloor());
        }

        if (steps.placeCeiling()) {
            VanillaBedrock.placeCeiling(
                primer,
                this.world,
                x,
                z,
                underground.bedrockCeiling(),
                BedrockFilter.CEILING_TOP
            );
        }
    }
}
