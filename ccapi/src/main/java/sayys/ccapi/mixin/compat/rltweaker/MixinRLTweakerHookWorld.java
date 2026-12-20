package sayys.ccapi.mixin.compat.rltweaker;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.GetCollisionBoxesEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * RLTweaker's patchFasterBlockCollision replaces World#getCollisionBoxes with a
 * scan that assumes Y to [0, 255],
 * and it reads sections as getBlockStorageArray()[chunkY] with a raw section
 * index. Below Y=0 the clamp leaves minChunkY above maxChunkY so the loop never
 * runs and nothing collides at all; the raw index would then throw, because
 * HeightContext stores negative sections at the tail of the array.
 *
 * Vanilla-height worlds fall through to RLTweaker untouched.
 */
@Pseudo
@Mixin(targets = "com.charles445.rltweaker.hook.HookWorld", remap = false)
public class MixinRLTweakerHookWorld {
    @WrapMethod(method = "getCollisionBoxes", remap = false)
    private static boolean ccapi$extendedCollisionBoxes(
        World world,
        Entity entity,
        AxisAlignedBB aabb,
        boolean stopOnFirst,
        List<AxisAlignedBB> list,
        Operation<Boolean> original
    ) {
        if (!HeightManager.isExtended(world)) {
            return original.call(world, entity, aabb, stopOnFirst, list);
        }

        if (MathHelper.floor(aabb.minY) - 1 >= 0 && MathHelper.floor(aabb.maxY) + 1 < HeightLayout.VANILLA.height()) {
            return original.call(world, entity, aabb, stopOnFirst, list);
        }

        return ccapi$collect(world, entity, aabb, stopOnFirst, list);
    }

    @Unique
    private static boolean ccapi$collect(
        World world,
        Entity entity,
        AxisAlignedBB aabb,
        boolean stopOnFirst,
        List<AxisAlignedBB> list
    ) {
        if (stopOnFirst) {
            if (aabb.minX < -30_000_000
                || aabb.maxX > 30_000_000
                || aabb.minZ < -30_000_000
                || aabb.maxZ > 30_000_000) {
                return true;
            }

            MinecraftForge.EVENT_BUS.post(new GetCollisionBoxesEvent(world, entity, aabb, list));

            if (!list.isEmpty()) {
                return true;
            }
        } else if (entity != null && entity.isOutsideBorder() == world.isInsideWorldBorder(entity)) {
            entity.setOutsideBorder(!entity.isOutsideBorder());
        }

        HeightContext heightContext = HeightManager.get(world);

        int minX = MathHelper.floor(aabb.minX) - 1;
        int maxX = MathHelper.floor(aabb.maxX) + 1;
        int minZ = MathHelper.floor(aabb.minZ) - 1;
        int maxZ = MathHelper.floor(aabb.maxZ) + 1;
        int minY = Math.max(MathHelper.floor(aabb.minY) - 1, heightContext.minY());
        int maxY = Math.min(MathHelper.floor(aabb.maxY) + 1, heightContext.topY() - 1);

        if (minY > maxY) {
            return !list.isEmpty();
        }

        WorldBorder border = world.getWorldBorder();
        boolean checkBorder = !stopOnFirst
            && entity != null
            && !entity.isOutsideBorder()
            && (minX < border.minX() || maxX + 1 > border.maxX() || minZ < border.minZ() || maxZ + 1 > border.maxZ());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int chunkX = SectionPos.blockToSectionCoord(minX); chunkX <= SectionPos.blockToSectionCoord(
            maxX
        ); chunkX++) {
            int sectionMinX = Math.max(minX, SectionPos.sectionToBlockCoord(chunkX));
            int sectionMaxX = Math.min(maxX, SectionPos.sectionToBlockCoord(chunkX) + SectionPos.SECTION_MAX_INDEX);

            for (int chunkZ = SectionPos.blockToSectionCoord(minZ); chunkZ <= SectionPos.blockToSectionCoord(
                maxZ
            ); chunkZ++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);

                if (chunk == null) {
                    continue;
                }

                int sectionMinZ = Math.max(minZ, SectionPos.sectionToBlockCoord(chunkZ));
                int sectionMaxZ = Math.min(maxZ, SectionPos.sectionToBlockCoord(chunkZ) + SectionPos.SECTION_MAX_INDEX);
                ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();

                for (int chunkY = SectionPos.blockToSectionCoord(minY); chunkY <= SectionPos.blockToSectionCoord(
                    maxY
                ); chunkY++) {
                    int index = heightContext.sectionToStorageIndex(chunkY);

                    if (index < 0 || index >= sections.length) {
                        continue;
                    }

                    ExtendedBlockStorage section = sections[index];

                    if (section == Chunk.NULL_BLOCK_STORAGE) {
                        continue;
                    }

                    int sectionMinY = Math.max(minY, SectionPos.sectionToBlockCoord(chunkY));
                    int sectionMaxY = Math.min(
                        maxY,
                        SectionPos.sectionToBlockCoord(chunkY) + SectionPos.SECTION_MAX_INDEX
                    );

                    for (int x = sectionMinX; x <= sectionMaxX; x++) {
                        boolean xBorder = x == minX || x == maxX;

                        for (int z = sectionMinZ; z <= sectionMaxZ; z++) {
                            boolean zBorder = z == minZ || z == maxZ;

                            if (xBorder && zBorder) {
                                continue;
                            }

                            for (int y = sectionMinY; y <= sectionMaxY; y++) {
                                if ((xBorder || zBorder) && (y == minY || y == maxY)) {
                                    continue;
                                }

                                pos.setPos(x, y, z);

                                IBlockState state = checkBorder && !border.contains(pos)
                                    ? Blocks.STONE.getDefaultState()
                                    : section.get(
                                        SectionPos.sectionRelative(x),
                                        SectionPos.sectionRelative(y),
                                        SectionPos.sectionRelative(z)
                                    );

                                state.addCollisionBoxToList(world, pos, aabb, list, entity, false);

                                if (stopOnFirst && !list.isEmpty()) {
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }

        return !list.isEmpty();
    }
}
