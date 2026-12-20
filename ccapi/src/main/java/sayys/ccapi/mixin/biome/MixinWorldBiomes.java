package sayys.ccapi.mixin.biome;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.platform.biome.BiomeState;

/**
 * Attaches the 3D biome state to every world. Worlds start with 2D biomes; server worlds resolve their state
 * while they are constructed, client worlds take what the server sent.
 */
@Mixin(World.class)
public abstract class MixinWorldBiomes implements BiomeState {
    @Unique
    private boolean ccapi$biomes3d;

    @Unique
    private long ccapi$biomeZoomSeed;

    @Unique
    private @Nullable BiomeSource ccapi$biomeSource;

    @Override
    public boolean ccapi$biomes3d() {
        return this.ccapi$biomes3d;
    }

    @Override
    public long ccapi$biomeZoomSeed() {
        return this.ccapi$biomeZoomSeed;
    }

    @Override
    public void ccapi$setBiomes3d(boolean enabled, long zoomSeed) {
        this.ccapi$biomes3d = enabled;
        this.ccapi$biomeZoomSeed = zoomSeed;
    }

    @Override
    public @Nullable BiomeSource ccapi$biomeSource() {
        return this.ccapi$biomeSource;
    }

    @Override
    public void ccapi$setBiomeSource(BiomeSource source) {
        this.ccapi$biomeSource = source;
    }
}
