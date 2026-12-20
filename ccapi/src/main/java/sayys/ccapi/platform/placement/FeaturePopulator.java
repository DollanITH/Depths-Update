package sayys.ccapi.platform.placement;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.block.BlockFalling;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.util.ReportedException;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.feature.OreFeature;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.FeatureReach;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.api.placement.WritableArea;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.placement.PlacementSeeds;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * Generates the registered features of a chunk: those of {@link FeatureReach#POPULATION} while 1.12.2 populates it,
 * those of {@link FeatureReach#REGION} once the chunks around it exist ({@link RegionFeatures}). Features limited to
 * biomes run only if one of their biomes occurs in the chunks they may change.
 */
public final class FeaturePopulator {
    private FeaturePopulator() {}

    /**
     * Generates the registered features of one half of the generation steps in a chunk.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param beforeStructures {@code true} for the steps before the chunk generator populates the chunk,
     *     {@code false} for those after it
     */
    public static void populate(World world, int chunkX, int chunkZ, boolean beforeStructures) {
        boolean region = RegionFeatures.isEnabled(world);

        run(
            world,
            chunkX,
            chunkZ,
            false,
            entry -> entry.step().isBeforeStructures() == beforeStructures
                && !(region && entry.reach() == FeatureReach.REGION)
        );
    }

    /**
     * Generates the region features of a chunk, over the 3x3 chunks around it, which are all loaded.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     */
    static void populateRegion(World world, int chunkX, int chunkZ) {
        run(world, chunkX, chunkZ, true, entry -> entry.reach() == FeatureReach.REGION);
    }

    private static void run(
        World world,
        int chunkX,
        int chunkZ,
        boolean region,
        Predicate<PlacedFeatures.Entry> selected
    ) {
        List<PlacedFeatures.Entry> entries = PlacedFeatures.registered();

        if (entries.isEmpty() || world.isRemote || world.getWorldType() == WorldType.DEBUG_ALL_BLOCK_STATES) {
            return;
        }

        UndergroundPolicy policy = null;
        boolean fallInstantly = BlockFalling.fallInstantly;
        WorldGenerationContext generation = null;
        BlockPos origin = null;
        WritableArea area = null;
        Random random = null;
        long decorationSeed = 0L;
        Set<Biome> areaBiomes = null;
        boolean areaKnown = false;

        try {
            for (PlacedFeatures.Entry entry : entries) {
                if (!selected.test(entry) || !entry.scope().dimensions().contains(world)) {
                    continue;
                }

                if (policy == null) {
                    policy = PolicyManager.get(world);
                }

                if (!policy.get(PolicyKeys.placement(entry.id()))) {
                    continue;
                }

                if (entry.scope().restrictsBiomes()) {
                    if (!areaKnown) {
                        areaBiomes = region
                            ? AreaBiomes.region(world, chunkX, chunkZ)
                            : AreaBiomes.around(world, chunkX, chunkZ);
                        areaKnown = true;
                    }

                    if (areaBiomes != null && areaBiomes.stream().noneMatch(entry.scope().biomes())) {
                        continue;
                    }
                }

                if (generation == null) {
                    generation = WorldGenerationContext.of(world);
                    // 1.12.2 decorates the square 8 to 23 blocks into a populated chunk; modern vanilla the chunk itself.
                    int offset = region ? 0 : SectionPos.SECTION_HALF_SIZE;
                    origin = new BlockPos(
                        SectionPos.sectionToBlockCoord(chunkX) + offset,
                        generation.minY(),
                        SectionPos.sectionToBlockCoord(chunkZ) + offset
                    );
                    area = region ? WritableArea.ofRegion(chunkX, chunkZ) : WritableArea.ofPopulation(chunkX, chunkZ);
                    random = new Random();
                    decorationSeed = PlacementSeeds.decorationSeed(
                        world.getSeed(),
                        SectionPos.sectionToBlockCoord(chunkX),
                        SectionPos.sectionToBlockCoord(chunkZ)
                    );
                    BlockFalling.fallInstantly = true;
                }

                random.setSeed(
                    PlacementSeeds.featureSeed(decorationSeed, entry.id().toString().hashCode(), entry.step().ordinal())
                );
                PlacementContext context = new PlacementContext(world, generation, entry.scope().biomes(), area);
                place(entry, PlacementNumbers.of(policy, entry), context, random, origin);
            }
        } finally {
            BlockFalling.fallInstantly = fallInstantly;
        }
    }

    private static void place(
        PlacedFeatures.Entry entry,
        PlacedFeature feature,
        PlacementContext context,
        Random random,
        BlockPos origin
    ) {
        try {
            OreFalls.setPlacingOres(feature.feature() instanceof OreFeature);
            feature.place(context, random, origin);
        } catch (ReportedException e) {
            throw e;
        } catch (RuntimeException e) {
            CrashReport report = CrashReport.makeCrashReport(e, "Feature placement");
            CrashReportCategory category = report.makeCategory("Feature");
            category.addCrashSection("Id", entry.id());
            category.addCrashSection("Step", entry.step());
            throw new ReportedException(report);
        } finally {
            OreFalls.setPlacingOres(false);
        }
    }
}
