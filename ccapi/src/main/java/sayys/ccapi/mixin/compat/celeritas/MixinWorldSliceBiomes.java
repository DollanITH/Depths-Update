package sayys.ccapi.mixin.compat.celeritas;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.taumc.celeritas.impl.world.WorldSlice;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSection;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.platform.biome.SectionBiomeSnapshot;

/**
 * Answers the biome lookups of Celeritas' world slices, which feed block colours and their blending, from
 * the 3D biomes captured with each copied section instead of one biome per column.
 */
@Mixin(value = WorldSlice.class, remap = false)
public abstract class MixinWorldSliceBiomes {
    @Shadow
    private ClonedChunkSection[] sections;

    @Shadow
    private int baseX;

    @Shadow
    private int baseY;

    @Shadow
    private int baseZ;

    @Shadow
    public static int getLocalSectionIndex(int x, int y, int z) {
        throw new AssertionError();
    }

    @WrapMethod(method = "getBiome(III)Lnet/minecraft/world/biome/Biome;")
    private Biome ccapi$getBiome3d(int x, int y, int z, Operation<Biome> original) {
        Biome biome = this.ccapi$blockBiome(x, y, z);

        if (biome != null) {
            return biome;
        }

        return original.call(x, y, z);
    }

    /** {@code IBlockAccess#getBiome}, which Celeritas answers per column. */
    @WrapMethod(method = "func_180494_b")
    private Biome ccapi$getBiome3d(BlockPos pos, Operation<Biome> original) {
        Biome biome = this.ccapi$blockBiome(pos.getX(), pos.getY(), pos.getZ());

        if (biome != null) {
            return biome;
        }

        return original.call(pos);
    }

    @Unique
    private @Nullable Biome ccapi$blockBiome(int x, int y, int z) {
        int index = getLocalSectionIndex((x - this.baseX) >> 4, (y - this.baseY) >> 4, (z - this.baseZ) >> 4);

        if (index < 0
            || index >= this.sections.length
            || !(this.sections[index] instanceof SectionBiomeSnapshot snapshot)) {
            return null;
        }

        Biome[] biomes = snapshot.ccapi$blockBiomes();

        return biomes == null
            ? null
            : biomes[SectionPos.sectionRelative(y) * ChunkColumns.COUNT + ChunkColumns.ofBlock(x, z)];
    }
}
