package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Where natural spawning tries a pack in a chunk of an extended world, as 26.4's {@code NaturalSpawner#getRandomPosWithin}:
 * X and Z drawn first, then Y from the bottom of the world up to one above the column's surface, both included.
 *
 * <p>1.12.2 draws Y below its column height rounded up to a whole section and, for a column without blocks above
 * {@code y = 0}, below its top section, which is no bound at all in a column empty above {@code y = 0}. Worlds of vanilla
 * height keep 1.12.2's code.</p>
 */
@Mixin(WorldEntitySpawner.class)
public abstract class MixinWorldEntitySpawner {
    @WrapMethod(method = "getRandomChunkPosition")
    private static BlockPos ccapi$spawnPositionAsModern(
        World world,
        int chunkX,
        int chunkZ,
        Operation<BlockPos> original
    ) {
        if (!HeightManager.isExtended(world)) {
            return original.call(world, chunkX, chunkZ);
        }

        Chunk chunk = world.getChunk(chunkX, chunkZ);
        int x = chunkX * SectionPos.SECTION_SIZE + world.rand.nextInt(SectionPos.SECTION_SIZE);
        int z = chunkZ * SectionPos.SECTION_SIZE + world.rand.nextInt(SectionPos.SECTION_SIZE);
        int minY = HeightManager.getMinY(world);
        // The heightmap holds the first Y above the column's top block, 26.4's WORLD_SURFACE.
        int topEmptyY = chunk.getHeightValue(SectionPos.sectionRelative(x), SectionPos.sectionRelative(z)) + 1;
        int y = minY + world.rand.nextInt(Math.max(topEmptyY - minY, 0) + 1);

        return new BlockPos(x, y, z);
    }
}
