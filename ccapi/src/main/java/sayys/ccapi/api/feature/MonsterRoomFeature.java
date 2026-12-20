package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.common.DungeonHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * A small room with a spawner and up to two chests, where it finds solid ground and ceiling and one to five openings
 * into caves.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.MonsterRoomFeature}. Like 1.12.2's
 * dungeon, it takes its mob from Forge's {@link DungeonHooks} and fills its chests from a loot table, so other mods can
 * extend both.</p>
 *
 * @param wall the block of the walls and ceiling, and of the floor where it is not mossy
 * @param mossyFloor the block of three quarters of the floor
 * @param lootTable the loot table of the chests
 */
public record MonsterRoomFeature(IBlockState wall, IBlockState mossyFloor, ResourceLocation lootTable)
    implements
        Feature {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);
    private static final int MIN_HALF_WIDTH = 2;
    private static final int HALF_WIDTH_RANGE = 2;
    private static final int FLOOR = -1;
    private static final int CEILING = 4;
    /** The openings to air in the walls a room needs at least and allows at most. */
    private static final int MIN_HOLES = 1;
    private static final int MAX_HOLES = 5;
    /** One floor block in this many is plain wall instead of mossy. */
    private static final int PLAIN_FLOOR_CHANCE = 4;
    private static final int CHESTS = 2;
    private static final int CHEST_ATTEMPTS = 3;

    public MonsterRoomFeature {
        Objects.requireNonNull(wall, "wall");
        Objects.requireNonNull(mossyFloor, "mossyFloor");
        Objects.requireNonNull(lootTable, "lootTable");
    }

    /**
     * Returns modern vanilla's monster room: cobblestone, a mossy cobblestone floor and vanilla's dungeon loot, at
     * every height.
     *
     * @return the feature
     */
    public static MonsterRoomFeature of() {
        return new MonsterRoomFeature(
            Blocks.COBBLESTONE.getDefaultState(),
            Blocks.MOSSY_COBBLESTONE.getDefaultState(),
            LootTableList.CHESTS_SIMPLE_DUNGEON
        );
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        int halfWidthX = random.nextInt(HALF_WIDTH_RANGE) + MIN_HALF_WIDTH;
        int minX = -halfWidthX - 1;
        int maxX = halfWidthX + 1;
        int halfWidthZ = random.nextInt(HALF_WIDTH_RANGE) + MIN_HALF_WIDTH;
        int minZ = -halfWidthZ - 1;
        int maxZ = halfWidthZ + 1;
        int holeCount = 0;

        for (int dx = minX; dx <= maxX; dx++) {
            for (int dy = FLOOR; dy <= CEILING; dy++) {
                for (int dz = minZ; dz <= maxZ; dz++) {
                    BlockPos holePos = origin.add(dx, dy, dz);
                    boolean solid = world.getBlockState(holePos).getMaterial().isSolid();

                    if ((dy == FLOOR || dy == CEILING) && !solid) {
                        return false;
                    }

                    if ((dx == minX || dx == maxX || dz == minZ || dz == maxZ)
                        && dy == 0
                        && world.isAirBlock(holePos)
                        && world.isAirBlock(holePos.up())) {
                        holeCount++;
                    }
                }
            }
        }

        if (holeCount < MIN_HOLES || holeCount > MAX_HOLES) {
            return false;
        }

        int bottom = context.generation().minY();

        for (int dx = minX; dx <= maxX; dx++) {
            for (int dy = CEILING - 1; dy >= FLOOR; dy--) {
                for (int dz = minZ; dz <= maxZ; dz++) {
                    BlockPos wallPos = origin.add(dx, dy, dz);
                    IBlockState wallState = world.getBlockState(wallPos);

                    if (dx != minX && dy != FLOOR && dz != minZ && dx != maxX && dz != maxZ) {
                        if (wallState.getBlock() != Blocks.CHEST && wallState.getBlock() != Blocks.MOB_SPAWNER) {
                            safeSetBlock(world, wallPos, Blocks.AIR.getDefaultState());
                        }
                    } else if (wallPos.getY() >= bottom
                        && !world.getBlockState(wallPos.down()).getMaterial().isSolid()) {
                        world.setBlockState(wallPos, Blocks.AIR.getDefaultState(), FeatureWrites.FLAGS);
                    } else if (wallState.getMaterial().isSolid() && wallState.getBlock() != Blocks.CHEST) {
                        safeSetBlock(
                            world,
                            wallPos,
                            dy == FLOOR && random.nextInt(PLAIN_FLOOR_CHANCE) != 0 ? this.mossyFloor : this.wall
                        );
                    }
                }
            }
        }

        for (int chest = 0; chest < CHESTS; chest++) {
            for (int attempt = 0; attempt < CHEST_ATTEMPTS; attempt++) {
                BlockPos chestPos = new BlockPos(
                    origin.getX() + random.nextInt(halfWidthX * 2 + 1) - halfWidthX,
                    origin.getY(),
                    origin.getZ() + random.nextInt(halfWidthZ * 2 + 1) - halfWidthZ
                );

                if (!world.isAirBlock(chestPos)) {
                    continue;
                }

                int walls = 0;

                for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                    if (world.getBlockState(chestPos.offset(side)).getMaterial().isSolid()) {
                        walls++;
                    }
                }

                if (walls == 1) {
                    safeSetBlock(
                        world,
                        chestPos,
                        Blocks.CHEST.correctFacing(world, chestPos, Blocks.CHEST.getDefaultState())
                    );
                    TileEntity chestEntity = world.getTileEntity(chestPos);

                    if (chestEntity instanceof TileEntityChest chestTile) {
                        chestTile.setLootTable(this.lootTable, random.nextLong());
                    }

                    break;
                }
            }
        }

        world.setBlockState(origin, Blocks.MOB_SPAWNER.getDefaultState(), FeatureWrites.FLAGS);

        if (world.getTileEntity(origin) instanceof TileEntityMobSpawner spawner) {
            spawner.getSpawnerBaseLogic().setEntityId(DungeonHooks.getRandomDungeonMob(random));
        } else {
            LOGGER.error(
                "Failed to fetch mob spawner entity at ({}, {}, {})",
                origin.getX(),
                origin.getY(),
                origin.getZ()
            );
        }

        return true;
    }

    /** Sets a block unless the block there is one features cannot replace, as modern vanilla's tag lists them. */
    private static void safeSetBlock(World world, BlockPos pos, IBlockState state) {
        if (!GeodeFeature.Materials.featuresCannotReplace(world.getBlockState(pos))) {
            world.setBlockState(pos, state, FeatureWrites.FLAGS);
        }
    }
}
