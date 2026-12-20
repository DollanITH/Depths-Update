package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.common.util.Constants;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.BlockPredicate;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WritableArea;

/**
 * A template of bones with an overlay of ore, buried 15 to 24 blocks below the lowest ground above it.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.FossilFeature}. It is skipped when more
 * corners of its box than allowed are air or fluid. The presets use 1.12.2's own eight fossils.</p>
 *
 * @param fossilStructures the base templates
 * @param overlayStructures the overlay of each base template, in the same order
 * @param fossilProcessors the processors of the base
 * @param maxEmptyCornersAllowed how many corners of the box may be air or fluid, from 0 to 7
 */
@Experimental
public record FossilFeature(
    List<ResourceLocation> fossilStructures,
    List<ResourceLocation> overlayStructures,
    List<TemplateProcessor> fossilProcessors,
    List<TemplateProcessor> overlayProcessors,
    int maxEmptyCornersAllowed
) implements Feature {
    private static final List<String> FOSSILS = List.of(
        "spine_01",
        "spine_02",
        "spine_03",
        "spine_04",
        "skull_01",
        "skull_02",
        "skull_03",
        "skull_04"
    );
    /** All corners but one of the fossil's box. */
    private static final int MAX_EMPTY_CORNERS = 7;
    private static final int MIN_BURIAL_DEPTH = 15;
    private static final int BURIAL_DEPTH_RANGE = 10;
    private static final int MIN_HEIGHT_ABOVE_BOTTOM = 10;
    private static final int BLOCK_UPDATE_FLAGS = Constants.BlockFlags.NO_RERENDER | Constants.BlockFlags.NO_OBSERVERS;

    public FossilFeature {
        fossilStructures = List.copyOf(fossilStructures);
        overlayStructures = List.copyOf(overlayStructures);
        fossilProcessors = List.copyOf(fossilProcessors);
        overlayProcessors = List.copyOf(overlayProcessors);

        if (fossilStructures.isEmpty() || fossilStructures.size() != overlayStructures.size()) {
            throw new IllegalArgumentException("Fossil structure lists must be equal lengths and not empty");
        }

        if (maxEmptyCornersAllowed < 0 || maxEmptyCornersAllowed > MAX_EMPTY_CORNERS) {
            throw new IllegalArgumentException(
                "Empty corners allowed must be from 0 to " + MAX_EMPTY_CORNERS + ": " + maxEmptyCornersAllowed
            );
        }
    }

    /**
     * Returns modern vanilla's {@code fossil_coal}: bones with integrity 0.9 and coal ore with integrity 0.1.
     *
     * @return the feature
     */
    public static FossilFeature coal() {
        return new FossilFeature(
            templates(""),
            templates("_coal"),
            List.of(TemplateProcessor.integrity(0.9F), keepProtected()),
            List.of(TemplateProcessor.integrity(0.1F), keepProtected()),
            4
        );
    }

    /**
     * Returns modern vanilla's {@code fossil_diamonds}: {@link #coal()} with another ore in place of coal ore.
     *
     * @param ore the ore, deepslate diamond ore in modern vanilla
     * @return the feature
     */
    public static FossilFeature diamonds(IBlockState ore) {
        return new FossilFeature(
            templates(""),
            templates("_coal"),
            List.of(TemplateProcessor.integrity(0.9F), keepProtected()),
            List.of(
                TemplateProcessor.integrity(0.1F),
                TemplateProcessor.replace(state -> state.getBlock() == Blocks.COAL_ORE, ore),
                keepProtected()
            ),
            4
        );
    }

    private static List<ResourceLocation> templates(String suffix) {
        return FOSSILS.stream().map(name -> new ResourceLocation("fossils/fossil_" + name + suffix)).toList();
    }

    private static TemplateProcessor keepProtected() {
        return TemplateProcessor.protect(BlockPredicate.matchesState(GeodeFeature.Materials::featuresCannotReplace));
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        Rotation rotation = Rotation.values()[random.nextInt(Rotation.values().length)];
        int index = random.nextInt(this.fossilStructures.size());
        Template fossil = TemplateFeature.load(world, this.fossilStructures.get(index));
        Template overlay = TemplateFeature.load(world, this.overlayStructures.get(index));

        if (fossil == null || overlay == null) {
            return false;
        }

        WritableArea area = context.area();
        int chunkMinX = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getX()));
        int chunkMinZ = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getZ()));
        StructureBoundingBox bounds = area != null
            ? new StructureBoundingBox(
                area.minX(),
                context.getMinY(),
                area.minZ(),
                area.maxX(),
                context.generation().maxY(),
                area.maxZ()
            )
            : new StructureBoundingBox(
                chunkMinX - SectionPos.SECTION_SIZE,
                context.getMinY(),
                chunkMinZ - SectionPos.SECTION_SIZE,
                chunkMinX + 2 * SectionPos.SECTION_SIZE - 1,
                context.generation().maxY(),
                chunkMinZ + 2 * SectionPos.SECTION_SIZE - 1
            );
        PlacementSettings settings = new PlacementSettings().setRotation(rotation)
            .setBoundingBox(bounds)
            .setRandom(random);
        BlockPos size = fossil.transformedSize(rotation);
        BlockPos lowCorner = origin.add(-size.getX() / 2, 0, -size.getZ() / 2);
        int lowestSurfaceY = origin.getY();

        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                lowestSurfaceY = Math.min(
                    lowestSurfaceY,
                    context.getHeight(Heightmap.OCEAN_FLOOR, lowCorner.getX() + x, lowCorner.getZ() + z)
                );
            }
        }

        int targetY = Math.max(
            lowestSurfaceY - MIN_BURIAL_DEPTH - random.nextInt(BURIAL_DEPTH_RANGE),
            context.getMinY() + MIN_HEIGHT_ABOVE_BOTTOM
        );
        BlockPos target = fossil.getZeroPositionWithTransform(
            new BlockPos(lowCorner.getX(), targetY, lowCorner.getZ()),
            Mirror.NONE,
            rotation
        );
        BlockPos far = target.add(Template.transformedBlockPos(settings, fossil.getSize().add(-1, -1, -1)));

        if (countEmptyCorners(context, new StructureBoundingBox(target, far)) > this.maxEmptyCornersAllowed) {
            return false;
        }

        TemplateFeature.place(world, fossil, target, settings, this.fossilProcessors, random, BLOCK_UPDATE_FLAGS);
        TemplateFeature.place(world, overlay, target, settings, this.overlayProcessors, random, BLOCK_UPDATE_FLAGS);

        return true;
    }

    /** Counts the corners of a box that are air or fluid; corners that may not be read count as empty. */
    private static int countEmptyCorners(PlacementContext context, StructureBoundingBox box) {
        return (int) Stream.of(
            new BlockPos(box.minX, box.minY, box.minZ),
            new BlockPos(box.maxX, box.minY, box.minZ),
            new BlockPos(box.minX, box.maxY, box.minZ),
            new BlockPos(box.maxX, box.maxY, box.minZ),
            new BlockPos(box.minX, box.minY, box.maxZ),
            new BlockPos(box.maxX, box.minY, box.maxZ),
            new BlockPos(box.minX, box.maxY, box.maxZ),
            new BlockPos(box.maxX, box.maxY, box.maxZ)
        ).filter(pos -> {
            if (!context.isWritable(pos)) {
                return true;
            }

            IBlockState state = context.getBlockState(pos);
            Block block = state.getBlock();

            return block.isAir(state, context.world(), pos)
                || block == Blocks.LAVA
                || block == Blocks.FLOWING_LAVA
                || block == Blocks.WATER
                || block == Blocks.FLOWING_WATER;
        }).count();
    }
}
