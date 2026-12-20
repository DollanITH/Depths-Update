package sayys.ccapi.api.block;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Supplier;

import git.jbredwards.fluidlogged_api.api.block.IFluidloggable;
import net.minecraft.block.Block;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.Optional;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.feature.SpeleothemShape;
import sayys.ccapi.platform.compat.FluidloggedCompat;
import sayys.ccapi.platform.world.FallingBlockDamage;

/**
 * A pointed block hanging from a ceiling as a stalactite or standing on a floor as a stalagmite, such as pointed
 * dripstone. Mods extend it for their own speleothems.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.block.SpeleothemBlock}. The block takes its thickness from
 * its neighbours and needs a sturdy face or the same speleothem behind it. A stalactite without support falls and hurts
 * what it lands on; under the block to grow on, it grows. Tips merge only with the same kind.</p>
 *
 * <p>With Fluidlogged API installed, speleothems hold water. {@link #TIP_DIRECTION} and {@link #THICKNESS} use all of
 * the metadata, so a subclass adds further properties only through {@link #getActualState}.</p>
 */
@Optional.Interface(iface = "git.jbredwards.fluidlogged_api.api.block.IFluidloggable", modid = FluidloggedCompat.MOD_ID)
public abstract class SpeleothemBlock extends Block implements IFluidloggable {
    /** The direction the speleothem points in: down for a stalactite, up for a stalagmite. */
    public static final PropertyDirection TIP_DIRECTION = PropertyDirection.create(
        "vertical_direction",
        EnumFacing.Plane.VERTICAL
    );
    /** The part of the speleothem the block is. */
    public static final PropertyEnum<SpeleothemThickness> THICKNESS = PropertyEnum.create(
        "thickness",
        SpeleothemThickness.class
    );

    /** Modern vanilla's chance per random tick that a stalactite grows. */
    private static final float GROWTH_CHANCE = 0.011377778F;
    private static final int STALAGMITE_SEARCH = 10;
    private static final int MAX_STALACTITE_HEIGHT_FOR_DAMAGE = 6;
    private static final float STALACTITE_DAMAGE_PER_FALL_DISTANCE_AND_SIZE = 1.0F;
    private static final int STALACTITE_MAX_DAMAGE = 40;
    private static final float STALAGMITE_EXTRA_FALL_DISTANCE = 2.5F;
    private static final float STALAGMITE_DAMAGE_MULTIPLIER = 2.0F;
    private static final int DEFAULT_MAX_GROWTH_LENGTH = 7;
    private static final double PIXELS_PER_BLOCK = 16.0D;
    /** The metadata bit of a speleothem pointing up; the thickness takes the bits below it. */
    private static final int TIP_UP_META_BIT = 8;
    private static final float LANDING_VOLUME = 2.0F;
    private static final float LANDING_MIN_PITCH = 0.9F;
    private static final float LANDING_PITCH_RANGE = 0.1F;

    // Modern vanilla's shapes: 6 pixels wide at the tip, 8, 10 and 12 further up.
    private static final AxisAlignedBB SHAPE_TIP_MERGE = column(6.0D, 0.0D, 16.0D);
    private static final AxisAlignedBB SHAPE_TIP_UP = column(6.0D, 0.0D, 11.0D);
    private static final AxisAlignedBB SHAPE_TIP_DOWN = column(6.0D, 5.0D, 16.0D);
    private static final AxisAlignedBB SHAPE_FRUSTUM = column(8.0D, 0.0D, 16.0D);
    private static final AxisAlignedBB SHAPE_MIDDLE = column(10.0D, 0.0D, 16.0D);
    private static final AxisAlignedBB SHAPE_BASE = column(12.0D, 0.0D, 16.0D);

    private final Supplier<IBlockState> blockToGrowOn;
    private final SpeleothemShape shape = new Shape();

    /**
     * Creates the block.
     *
     * @param blockToGrowOn the block a stalactite grows under, asked for when first needed, so it may come from
     *     another mod by id
     */
    protected SpeleothemBlock(Material material, Supplier<IBlockState> blockToGrowOn) {
        this(material, material.getMaterialMapColor(), blockToGrowOn);
    }

    /**
     * Creates the block.
     *
     * @param mapColor the colour on maps
     * @param blockToGrowOn the block a stalactite grows under, asked for when first needed, so it may come from
     *     another mod by id
     */
    protected SpeleothemBlock(Material material, MapColor mapColor, Supplier<IBlockState> blockToGrowOn) {
        super(material, mapColor);
        this.blockToGrowOn = Objects.requireNonNull(blockToGrowOn, "blockToGrowOn");
        this.setDefaultState(
            this.blockState.getBaseState()
                .withProperty(TIP_DIRECTION, EnumFacing.UP)
                .withProperty(THICKNESS, SpeleothemThickness.TIP)
        );
        this.setTickRandomly(true);
        this.setLightOpacity(0);
    }

    private static AxisAlignedBB column(double width, double minY, double maxY) {
        double half = width / 2.0D / PIXELS_PER_BLOCK;

        return new AxisAlignedBB(
            0.5D - half,
            minY / PIXELS_PER_BLOCK,
            0.5D - half,
            0.5D + half,
            maxY / PIXELS_PER_BLOCK,
            0.5D + half
        );
    }

    /** Returns the sound of a falling stalactite that breaks where it lands. */
    protected abstract SoundEvent getLandingSound();

    /**
     * Returns how many blocks of a stalactite are searched for a tip that still grows. A stalactite can become one
     * block longer than this.
     *
     * @return the number of blocks, 7 for pointed dripstone
     */
    protected int getMaxGrowthLength() {
        return DEFAULT_MAX_GROWTH_LENGTH;
    }

    /**
     * Returns how far the block is moved from the centre at most, on either horizontal axis.
     *
     * @return the offset in blocks, as far as the base leaves room
     */
    protected double getMaxHorizontalOffset() {
        return SHAPE_BASE.minX;
    }

    /**
     * Tests whether the stalactite starting at a position grows: by default, when it hangs from the block to grow
     * on.
     *
     * @param pos the highest block of the stalactite
     */
    protected boolean canGrow(World world, BlockPos pos) {
        return world.getBlockState(pos.up()).getBlock() == this.blockToGrowOn.get().getBlock();
    }

    /**
     * Tests whether a block stops the search for a stalagmite below a growing stalactite; fluids always stop it.
     *
     * @param state the block
     * @return {@code true} to stop; by default never
     */
    protected boolean blocksStalagmiteScan(World world, BlockPos pos, IBlockState state) {
        return false;
    }

    /**
     * Returns the block as the pointed block of the speleothem features, waterlogged where it replaces water.
     *
     * @return the shape
     */
    public SpeleothemShape shape() {
        return this.shape;
    }

    /** Returns the block a stalactite grows under. */
    public IBlockState blockToGrowOn() {
        return this.blockToGrowOn.get();
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, TIP_DIRECTION, THICKNESS);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int meta = state.getValue(THICKNESS).ordinal();

        return state.getValue(TIP_DIRECTION) == EnumFacing.UP ? meta | TIP_UP_META_BIT : meta;
    }

    @SuppressWarnings("deprecation")
    @Override
    public IBlockState getStateFromMeta(int meta) {
        SpeleothemThickness[] thicknesses = SpeleothemThickness.values();

        return this.getDefaultState()
            .withProperty(TIP_DIRECTION, (meta & TIP_UP_META_BIT) != 0 ? EnumFacing.UP : EnumFacing.DOWN)
            .withProperty(THICKNESS, thicknesses[Math.min(meta & (TIP_UP_META_BIT - 1), thicknesses.length - 1)]);
    }

    @SuppressWarnings("deprecation")
    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        AxisAlignedBB shape = switch (state.getValue(THICKNESS)) {
            case TIP_MERGE -> SHAPE_TIP_MERGE;
            case TIP -> state.getValue(TIP_DIRECTION) == EnumFacing.UP ? SHAPE_TIP_UP : SHAPE_TIP_DOWN;
            case FRUSTUM -> SHAPE_FRUSTUM;
            case MIDDLE -> SHAPE_MIDDLE;
            case BASE -> SHAPE_BASE;
        };

        return shape.offset(state.getOffset(source, pos));
    }

    @Override
    public EnumOffsetType getOffsetType() {
        return EnumOffsetType.XZ;
    }

    /** 1.12.2's offset of up to 4 pixels, clamped as modern vanilla clamps it for speleothems. */
    @SuppressWarnings("deprecation")
    @Override
    public Vec3d getOffset(IBlockState state, IBlockAccess world, BlockPos pos) {
        Vec3d offset = super.getOffset(state, world, pos);
        double max = this.getMaxHorizontalOffset();

        return new Vec3d(MathHelper.clamp(offset.x, -max, max), 0.0D, MathHelper.clamp(offset.z, -max, max));
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @SuppressWarnings("deprecation")
    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    /** A piston breaks a speleothem and drops it, as modern vanilla's {@code PushReaction.POPPED}. */
    @SuppressWarnings("deprecation")
    @Override
    public EnumPushReaction getPushReaction(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    /** No mob spawns on a speleothem, as on modern vanilla's, whose top is never sturdy. */
    @Override
    public boolean canCreatureSpawn(
        IBlockState state,
        IBlockAccess world,
        BlockPos pos,
        EntityLiving.SpawnPlacementType type
    ) {
        return false;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return this.isValidPlacement(world, pos, EnumFacing.DOWN) || this.isValidPlacement(world, pos, EnumFacing.UP);
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
        return this.canPlaceBlockAt(world, pos);
    }

    @Override
    public IBlockState getStateForPlacement(
        World world,
        BlockPos pos,
        EnumFacing facing,
        float hitX,
        float hitY,
        float hitZ,
        int meta,
        EntityLivingBase placer,
        EnumHand hand
    ) {
        EnumFacing tipDirection = this.calculateTipDirection(world, pos, facing.getOpposite());

        if (tipDirection == null) {
            return this.getDefaultState();
        }

        boolean mergeOpposingTips = placer == null || !placer.isSneaking();

        return this.getDefaultState()
            .withProperty(TIP_DIRECTION, tipDirection)
            .withProperty(THICKNESS, this.calculateThickness(world, pos, tipDirection, mergeOpposingTips));
    }

    private @Nullable EnumFacing calculateTipDirection(
        IBlockAccess world,
        BlockPos pos,
        EnumFacing defaultTipDirection
    ) {
        if (defaultTipDirection.getAxis() != EnumFacing.Axis.Y) {
            return null;
        }

        if (this.isValidPlacement(world, pos, defaultTipDirection)) {
            return defaultTipDirection;
        }

        return this.isValidPlacement(world, pos, defaultTipDirection.getOpposite())
            ? defaultTipDirection.getOpposite()
            : null;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        // Only a falling stalactite comes to rest where it cannot stay: it breaks where it lands.
        if (!world.isRemote && !this.isValidPlacement(world, pos, state.getValue(TIP_DIRECTION))) {
            world.playSound(
                null,
                pos,
                this.getLandingSound(),
                SoundCategory.BLOCKS,
                LANDING_VOLUME,
                LANDING_MIN_PITCH + world.rand.nextFloat() * LANDING_PITCH_RANGE
            );
            world.destroyBlock(pos, true);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbour, BlockPos fromPos) {
        // Modern vanilla reacts only to the blocks above and below.
        if (world.isRemote || fromPos.getX() != pos.getX() || fromPos.getZ() != pos.getZ()) {
            return;
        }

        EnumFacing tipDirection = state.getValue(TIP_DIRECTION);

        if (!this.isValidPlacement(world, pos, tipDirection)) {
            world.scheduleUpdate(pos, this, tipDirection == EnumFacing.DOWN ? 2 : 1);

            return;
        }

        boolean mergeOpposingTips = state.getValue(THICKNESS) == SpeleothemThickness.TIP_MERGE;
        SpeleothemThickness thickness = this.calculateThickness(world, pos, tipDirection, mergeOpposingTips);

        if (thickness != state.getValue(THICKNESS)) {
            world.setBlockState(pos, state.withProperty(THICKNESS, thickness), Constants.BlockFlags.DEFAULT);
        }
    }

    /** The scheduled tick, after the support went: a stalagmite breaks, a stalactite falls. */
    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (this.isValidPlacement(world, pos, state.getValue(TIP_DIRECTION))) {
            return;
        }

        if (isStalactite(state)) {
            spawnFallingStalactite(state, world, pos);
        } else {
            world.destroyBlock(pos, true);
        }
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (random.nextFloat() < GROWTH_CHANCE && isStalactiteStartPos(state, world, pos)) {
            this.growStalactiteOrStalagmiteIfPossible(state, world, pos, random);
        }
    }

    /**
     * Turns a stalactite into falling blocks, from a position down to its tip, which hurts what it lands on.
     *
     * @param state the block at the position
     * @param pos the highest position that falls
     */
    protected static void spawnFallingStalactite(IBlockState state, World world, BlockPos pos) {
        BlockPos.MutableBlockPos fallPos = new BlockPos.MutableBlockPos(pos);

        for (IBlockState fallState = state; isStalactite(fallState); fallState = world.getBlockState(fallPos)) {
            EntityFallingBlock entity = new EntityFallingBlock(
                world,
                fallPos.getX() + 0.5D,
                fallPos.getY(),
                fallPos.getZ() + 0.5D,
                fallState
            );
            boolean tip = isTip(fallState, true);
            entity.shouldDropItem = true;
            entity.fallTime = 1;

            if (tip) {
                // Only the tip hurts, with the length of the stalactite (at least 6) per block fallen, up to 40.
                int size = Math.max(1 + pos.getY() - fallPos.getY(), MAX_STALACTITE_HEIGHT_FOR_DAMAGE);
                entity.setHurtEntities(true);
                FallingBlockDamage.set(
                    entity,
                    STALACTITE_DAMAGE_PER_FALL_DISTANCE_AND_SIZE * size,
                    STALACTITE_MAX_DAMAGE
                );
            }

            world.spawnEntity(entity);
            world.setBlockToAir(fallPos);

            if (tip) {
                break;
            }

            fallPos.move(EnumFacing.DOWN);
        }
    }

    /**
     * Grows the stalactite starting at a position, down or as a stalagmite below it, if it can grow.
     *
     * @param stalactiteStartState the highest block of the stalactite
     */
    public void growStalactiteOrStalagmiteIfPossible(
        IBlockState stalactiteStartState,
        World world,
        BlockPos stalactiteStartPos,
        Random random
    ) {
        if (!this.canGrow(world, stalactiteStartPos)) {
            return;
        }

        BlockPos tipPos = findTip(stalactiteStartState, world, stalactiteStartPos, this.getMaxGrowthLength(), false);

        if (tipPos == null) {
            return;
        }

        IBlockState tipState = world.getBlockState(tipPos);

        if (isFreeHangingStalactite(world, tipPos, tipState) && this.canTipGrow(tipState, world, tipPos)) {
            List<EnumFacing> directions = this.getNaturalGrowthDirections();
            EnumFacing direction = directions.isEmpty() ? null : directions.get(random.nextInt(directions.size()));

            if (direction == EnumFacing.DOWN) {
                this.grow(world, tipPos, EnumFacing.DOWN);
            } else if (direction == EnumFacing.UP) {
                this.growStalagmiteBelow(world, tipPos);
            }
        }
    }

    /**
     * Returns the directions a stalactite grows in, one picked at random each time: {@code DOWN} lengthens it,
     * {@code UP} grows a stalagmite below it. An empty list stops growth.
     *
     * @return the directions, {@code UP} then {@code DOWN} by default, as vanilla's
     */
    protected List<EnumFacing> getNaturalGrowthDirections() {
        return List.of(EnumFacing.UP, EnumFacing.DOWN);
    }

    /**
     * Tests whether a growing tip merges with the opposite tip it reaches. Where it does not, the tips stay apart.
     *
     * @return {@code true} by default
     */
    protected boolean shouldMergeTips() {
        return true;
    }

    private boolean canTipGrow(IBlockState tipState, World world, BlockPos tipPos) {
        EnumFacing growDirection = tipState.getValue(TIP_DIRECTION);
        BlockPos growPos = tipPos.offset(growDirection);
        IBlockState growState = world.getBlockState(growPos);

        if (hasFluid(world, growPos, growState)) {
            return false;
        }

        return world.isAirBlock(growPos) || this.isUnmergedTipWithDirection(growState, growDirection.getOpposite());
    }

    private boolean isUnmergedTipWithDirection(IBlockState state, EnumFacing tipDirection) {
        return state.getBlock() == this && isTip(state, false) && state.getValue(TIP_DIRECTION) == tipDirection;
    }

    private void grow(World world, BlockPos growFromPos, EnumFacing growToDirection) {
        BlockPos targetPos = growFromPos.offset(growToDirection);
        IBlockState targetState = world.getBlockState(targetPos);

        if (this.isUnmergedTipWithDirection(targetState, growToDirection.getOpposite()) && this.shouldMergeTips()) {
            this.createMergedTips(targetState, world, targetPos);
        } else if (world.isAirBlock(targetPos) || targetState.getMaterial() == Material.WATER) {
            this.placeSpeleothem(
                world,
                targetPos,
                growToDirection,
                SpeleothemThickness.TIP,
                Constants.BlockFlags.DEFAULT
            );
        }
    }

    private void createMergedTips(IBlockState tipState, World world, BlockPos tipPos) {
        boolean stalagmite = tipState.getValue(TIP_DIRECTION) == EnumFacing.UP;
        BlockPos stalactitePos = stalagmite ? tipPos.up() : tipPos;
        BlockPos stalagmitePos = stalagmite ? tipPos : tipPos.down();

        this.placeSpeleothem(
            world,
            stalactitePos,
            EnumFacing.DOWN,
            SpeleothemThickness.TIP_MERGE,
            Constants.BlockFlags.DEFAULT
        );
        this.placeSpeleothem(
            world,
            stalagmitePos,
            EnumFacing.UP,
            SpeleothemThickness.TIP_MERGE,
            Constants.BlockFlags.DEFAULT
        );
    }

    private void growStalagmiteBelow(World world, BlockPos posAboveStalagmite) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(posAboveStalagmite);

        for (int i = 0; i < STALAGMITE_SEARCH; i++) {
            pos.move(EnumFacing.DOWN);
            IBlockState state = world.getBlockState(pos);

            if (hasFluid(world, pos, state)) {
                return;
            }

            if (this.isUnmergedTipWithDirection(state, EnumFacing.UP) && this.canTipGrow(state, world, pos)) {
                this.grow(world, pos, EnumFacing.UP);

                return;
            }

            if (this.isValidPlacement(world, pos, EnumFacing.UP)
                && world.getBlockState(pos.down()).getMaterial() != Material.WATER) {
                this.grow(world, pos.down(), EnumFacing.UP);

                return;
            }

            if (this.blocksStalagmiteScan(world, pos, state)) {
                return;
            }
        }
    }

    private static boolean hasFluid(IBlockAccess world, BlockPos pos, IBlockState state) {
        return state.getMaterial().isLiquid() || FluidloggedCompat.hasFluid(world, pos);
    }

    /**
     * Places one block of this speleothem, waterlogged with Fluidlogged API where it replaces water.
     *
     * @param tipDirection the direction it points in
     * @param thickness the part of the speleothem
     * @param flags the flags of {@link World#setBlockState(BlockPos, IBlockState, int)}
     */
    protected void placeSpeleothem(
        World world,
        BlockPos pos,
        EnumFacing tipDirection,
        SpeleothemThickness thickness,
        int flags
    ) {
        placeWaterlogged(
            world,
            pos,
            this.getDefaultState().withProperty(TIP_DIRECTION, tipDirection).withProperty(THICKNESS, thickness),
            flags
        );
    }

    private static void placeWaterlogged(World world, BlockPos pos, IBlockState state, int flags) {
        boolean inWater = world.getBlockState(pos).getMaterial() == Material.WATER;
        world.setBlockState(pos, state, flags);

        if (inWater) {
            FluidloggedCompat.logWater(world, pos, state);
        }
    }

    /**
     * Hurts an entity falling onto a stalagmite's tip more, as modern vanilla's pointed dripstone. Call it from
     * {@link #onFallenUpon} in a block whose stalagmites hurt.
     *
     * @param entity the falling entity
     * @param fallDistance the distance it fell
     */
    protected void fallOnDamage(World world, BlockPos pos, Entity entity, float fallDistance) {
        IBlockState state = world.getBlockState(pos);

        if (state.getValue(TIP_DIRECTION) == EnumFacing.UP && state.getValue(THICKNESS) == SpeleothemThickness.TIP) {
            entity.fall(fallDistance + STALAGMITE_EXTRA_FALL_DISTANCE, STALAGMITE_DAMAGE_MULTIPLIER);
        } else {
            super.onFallenUpon(world, pos, entity, fallDistance);
        }
    }

    /** Recomputes the thickness of a speleothem from its neighbours, merging opposite tips. */
    public static void refreshThickness(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);

        if (!(state.getBlock() instanceof SpeleothemBlock block)) {
            return;
        }

        SpeleothemThickness thickness = block.calculateThickness(world, pos, state.getValue(TIP_DIRECTION), true);

        if (thickness != state.getValue(THICKNESS)) {
            world.setBlockState(pos, state.withProperty(THICKNESS, thickness), Constants.BlockFlags.SEND_TO_CLIENTS);
        }
    }

    /**
     * Computes the thickness of this speleothem at a position from the blocks in front of and behind it.
     *
     * @param tipDirection the direction it points in
     * @param mergeOpposingTips whether a tip meeting an opposite tip of the same kind merges with it
     */
    public SpeleothemThickness calculateThickness(
        IBlockAccess world,
        BlockPos pos,
        EnumFacing tipDirection,
        boolean mergeOpposingTips
    ) {
        EnumFacing baseDirection = tipDirection.getOpposite();
        IBlockState inFront = world.getBlockState(pos.offset(tipDirection));

        if (isSpeleothemWithDirection(inFront, baseDirection) && inFront.getBlock() == this) {
            return !mergeOpposingTips && inFront.getValue(THICKNESS) != SpeleothemThickness.TIP_MERGE
                ? SpeleothemThickness.TIP
                : SpeleothemThickness.TIP_MERGE;
        }

        if (!isSpeleothemWithDirection(inFront, tipDirection)) {
            return SpeleothemThickness.TIP;
        }

        SpeleothemThickness inFrontThickness = inFront.getValue(THICKNESS);

        if (inFrontThickness == SpeleothemThickness.TIP || inFrontThickness == SpeleothemThickness.TIP_MERGE) {
            return SpeleothemThickness.FRUSTUM;
        }

        return isSpeleothemWithDirection(world.getBlockState(pos.offset(baseDirection)), tipDirection)
            ? SpeleothemThickness.MIDDLE
            : SpeleothemThickness.BASE;
    }

    /**
     * Tests whether this speleothem may stand at a position: behind it a sturdy face or the same kind pointing the
     * same way.
     *
     * @param tipDirection the direction it points in
     */
    public boolean isValidPlacement(IBlockAccess world, BlockPos pos, EnumFacing tipDirection) {
        BlockPos behindPos = pos.offset(tipDirection.getOpposite());
        IBlockState behind = world.getBlockState(behindPos);

        return behind.isSideSolid(world, behindPos, tipDirection)
            || (behind.getBlock() == this && isSpeleothemWithDirection(behind, tipDirection));
    }

    /**
     * Tests whether a block is a speleothem of any kind pointing in a direction.
     *
     * @param state the block
     */
    public static boolean isSpeleothemWithDirection(IBlockState state, EnumFacing tipDirection) {
        return state.getBlock() instanceof SpeleothemBlock && state.getValue(TIP_DIRECTION) == tipDirection;
    }

    /**
     * Tests whether a block is a stalactite of any kind.
     *
     * @param state the block
     */
    public static boolean isStalactite(IBlockState state) {
        return isSpeleothemWithDirection(state, EnumFacing.DOWN);
    }

    /**
     * Tests whether a block is a stalagmite of any kind.
     *
     * @param state the block
     */
    public static boolean isStalagmite(IBlockState state) {
        return isSpeleothemWithDirection(state, EnumFacing.UP);
    }

    /**
     * Tests whether a block is the tip of a speleothem of any kind.
     *
     * @param state the block
     * @param includeMergedTip whether a merged tip counts
     */
    public static boolean isTip(IBlockState state, boolean includeMergedTip) {
        if (!(state.getBlock() instanceof SpeleothemBlock)) {
            return false;
        }

        SpeleothemThickness thickness = state.getValue(THICKNESS);

        return thickness == SpeleothemThickness.TIP || (includeMergedTip && thickness == SpeleothemThickness.TIP_MERGE);
    }

    /**
     * Tests whether a block is the free tip of a stalactite, the tip that drips and grows: not merged and holding
     * no fluid.
     *
     * @param state the block
     */
    public static boolean isFreeHangingStalactite(IBlockAccess world, BlockPos pos, IBlockState state) {
        return isStalactite(state)
            && state.getValue(THICKNESS) == SpeleothemThickness.TIP
            && !FluidloggedCompat.hasFluid(world, pos);
    }

    /**
     * Tests whether a block is the highest block of a stalactite.
     *
     * @param state the block
     * @return {@code true} if it is a stalactite without the same kind above it
     */
    public static boolean isStalactiteStartPos(IBlockState state, IBlockAccess world, BlockPos pos) {
        return isStalactite(state) && world.getBlockState(pos.up()).getBlock() != state.getBlock();
    }

    /**
     * Finds the tip of a speleothem, following blocks of the same kind in its direction.
     *
     * @param state the block to start from
     * @param maxSearchLength how many blocks to look at, the start included
     * @param includeMergedTip whether a merged tip counts
     * @return the position of the tip, or {@code null} if none is within reach
     */
    public static @Nullable BlockPos findTip(
        IBlockState state,
        IBlockAccess world,
        BlockPos pos,
        int maxSearchLength,
        boolean includeMergedTip
    ) {
        if (isTip(state, includeMergedTip)) {
            return pos;
        }

        EnumFacing searchDirection = state.getValue(TIP_DIRECTION);
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos(pos);

        for (int i = 1; i < maxSearchLength; i++) {
            mutablePos.move(searchDirection);
            IBlockState checkState = world.getBlockState(mutablePos);

            if (isTip(checkState, includeMergedTip)) {
                return mutablePos.toImmutable();
            }

            if (checkState.getBlock() != state.getBlock() || checkState.getValue(TIP_DIRECTION) != searchDirection) {
                return null;
            }
        }

        return null;
    }

    /** The block as the pointed block of the speleothem features. */
    private final class Shape implements SpeleothemShape {
        @Override
        public Block block() {
            return SpeleothemBlock.this;
        }

        @Override
        public IBlockState state(EnumFacing tipDirection, SpeleothemThickness thickness) {
            return SpeleothemBlock.this.getDefaultState()
                .withProperty(TIP_DIRECTION, tipDirection)
                .withProperty(THICKNESS, thickness);
        }

        @Override
        public void place(World world, BlockPos pos, IBlockState state) {
            placeWaterlogged(world, pos, state, Constants.BlockFlags.SEND_TO_CLIENTS);
        }
    }
}
