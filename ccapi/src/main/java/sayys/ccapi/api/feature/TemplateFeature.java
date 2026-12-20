package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.Weighted;
import sayys.ccapi.api.placement.WritableArea;

/**
 * A structure template from a weighted list, with a random rotation, centred on the position.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.TemplateFeature}. Templates are read in
 * 1.12.2's format from the world's {@code structures} folder or from {@code assets/<namespace>/structures/<path>.nbt}
 * in a mod. 1.12.2 caches them by path alone, so use paths no other mod uses.</p>
 *
 * @param templates the templates with their weights
 * @param processors the processors every block passes through, in order
 */
@Experimental
public record TemplateFeature(List<Weighted<Entry>> templates, List<TemplateProcessor> processors) implements Feature {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);
    private static final Set<ResourceLocation> MISSING = ConcurrentHashMap.newKeySet();

    public TemplateFeature {
        templates = List.copyOf(templates);
        processors = List.copyOf(processors);

        if (Weighted.totalWeight(templates) == 0) {
            throw new IllegalArgumentException("Weighted list is empty");
        }
    }

    /**
     * Returns a feature placing one template in any rotation.
     *
     * @param template the template's id
     */
    public static TemplateFeature simple(ResourceLocation template, TemplateProcessor... processors) {
        return new TemplateFeature(List.of(new Weighted<>(Entry.of(template), 1)), List.of(processors));
    }

    /**
     * A template and the rotations it may be placed in.
     *
     * @param template the template's id
     * @param rotations the rotations, one chosen at random
     */
    public record Entry(ResourceLocation template, List<Rotation> rotations) {
        public Entry {
            Objects.requireNonNull(template, "template");
            rotations = List.copyOf(rotations);

            if (rotations.isEmpty()) {
                throw new IllegalArgumentException("No rotation for " + template);
            }
        }

        /**
         * Returns an entry in any rotation.
         *
         * @param template the template's id
         */
        public static Entry of(ResourceLocation template) {
            return new Entry(template, List.of(Rotation.values()));
        }
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        Entry entry = Weighted.choose(this.templates, random);
        Rotation rotation = entry.rotations().get(random.nextInt(entry.rotations().size()));
        Template template = load(context.world(), entry.template());

        if (template == null) {
            return false;
        }

        BlockPos pos = origin.add(centreOffset(rotation, template.getSize()));
        PlacementSettings settings = new PlacementSettings().setRotation(rotation).setRandom(random);
        WritableArea area = context.area();

        if (area != null) {
            settings.setBoundingBox(
                new StructureBoundingBox(
                    area.minX(),
                    context.getMinY(),
                    area.minZ(),
                    area.maxX(),
                    context.generation().maxY(),
                    area.maxZ()
                )
            );
        }

        return place(context.world(), template, pos, settings, this.processors, random, FeatureWrites.FLAGS);
    }

    /**
     * The offset from a position to the template's origin that centres it there, as modern vanilla centres it: half
     * its size along each horizontal axis, turned with the template.
     */
    static Vec3i centreOffset(Rotation rotation, BlockPos size) {
        Vec3i x = rotation.rotate(EnumFacing.WEST).getDirectionVec();
        Vec3i z = rotation.rotate(EnumFacing.NORTH).getDirectionVec();
        int halfX = size.getX() / 2;
        int halfZ = size.getZ() / 2;

        return new Vec3i(x.getX() * halfX + z.getX() * halfZ, 0, x.getZ() * halfX + z.getZ() * halfZ);
    }

    /**
     * Loads a template, logging once for a template that does not exist.
     *
     * @return the template, or {@code null} if it is missing or empty
     */
    static @Nullable Template load(World world, ResourceLocation id) {
        Template template = world.getSaveHandler().getStructureTemplateManager().get(world.getMinecraftServer(), id);

        if (template == null
            || template.getSize().getX() < 1
            || template.getSize().getY() < 1
            || template.getSize().getZ() < 1) {
            if (MISSING.add(id)) {
                LOGGER.warn("Structure template {} is missing or empty", id);
            }

            return null;
        }

        return template;
    }

    /** Places a template through processors, as modern vanilla's {@code StructureTemplate#placeInWorld}. */
    static boolean place(
        World world,
        Template template,
        BlockPos pos,
        PlacementSettings settings,
        List<TemplateProcessor> processors,
        Random random,
        int flags
    ) {
        ITemplateProcessor processor = processors.isEmpty() ? null : (blockWorld, blockPos, block) -> {
            Template.BlockInfo result = block;

            for (TemplateProcessor next : processors) {
                result = next.process(blockWorld, blockPos, result, random);

                if (result == null) {
                    return null;
                }
            }

            return result;
        };

        template.addBlocksToWorld(world, pos, processor, settings, flags);

        return true;
    }
}
