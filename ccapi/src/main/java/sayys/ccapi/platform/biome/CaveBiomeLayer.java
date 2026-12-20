package sayys.ccapi.platform.biome;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.biome.BiomeSet;
import sayys.ccapi.api.biome.BiomeSource;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.ClassicClimate;
import sayys.ccapi.api.biome.Climate;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.core.biome.CaveBiomeSource;

/** Puts the cave biomes registered for a dimension, as far as its policy allows them, over its biome source. */
final class CaveBiomeLayer {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private CaveBiomeLayer() {}

    static BiomeSource wrap(World world, BiomeSource source) {
        int dimensionId = world.provider.getDimension();
        List<Climate.Entry<Biome>> registered = CaveBiomes.registered(dimensionId);

        if (registered.isEmpty()) {
            return source;
        }

        UndergroundPolicy policy = CCAPI.getPolicy(world);

        if (!policy.get(PolicyKeys.CAVE_BIOMES_ENABLED)) {
            LOGGER.info("Cave biomes of dimension {} are switched off", dimensionId);

            return source;
        }

        List<Climate.Entry<Biome>> enabled = new ArrayList<>();
        Map<Biome, BiomeSet> surfaceConditions = new HashMap<>();

        for (Climate.Entry<Biome> entry : registered) {
            PolicyKey<Boolean> key = CaveBiomes.key(entry.value());

            if (key == null || policy.get(key)) {
                enabled.add(withOffset(entry, offset(policy, entry.value(), dimensionId)));
                surfaceBiomes(policy, entry.value()).ifPresent(set -> surfaceConditions.put(entry.value(), set));
            }
        }

        LOGGER.info(
            "Cave biomes of dimension {}: {}",
            dimensionId,
            enabled.stream()
                .map(
                    entry -> entry.value().getRegistryName() + (entry.parameters().offset() == 0L
                        ? ""
                        : " (offset " + Climate.unquantizeCoord(entry.parameters().offset()) + ")") + (surfaceConditions
                            .containsKey(entry.value()) ? " (under " + surfaceConditions.get(entry.value()) + ")" : "")
                )
                .distinct()
                .toList()
        );

        return enabled.isEmpty()
            ? source
            : new CaveBiomeSource(
                source,
                new ClassicClimate(world.getSeed()),
                enabled,
                surfaceConditions,
                policy.get(PolicyKeys.SEA_LEVEL)
            );
    }

    private static Optional<BiomeSet> surfaceBiomes(UndergroundPolicy policy, Biome biome) {
        PolicyKey<Optional<BiomeSet>> key = CaveBiomes.surfaceBiomesKey(biome);

        return key == null ? Optional.empty() : policy.get(key);
    }

    private static double offset(UndergroundPolicy policy, Biome biome, int dimensionId) {
        PolicyKey<Double> key = CaveBiomes.offsetKey(biome);
        double offset = key == null ? 0.0 : policy.get(key);

        if (offset < 0.0 || offset > 1.0) {
            LOGGER.error("Ignoring {}={} for dimension {}: it has to be from 0 to 1", key, offset, dimensionId);

            return 0.0;
        }

        return offset;
    }

    /** Adds a policy offset to a biome's points, capped at the largest offset of modern vanilla, 1. */
    private static Climate.Entry<Biome> withOffset(Climate.Entry<Biome> entry, double offset) {
        if (offset == 0.0) {
            return entry;
        }

        Climate.ParameterPoint point = entry.parameters();
        long total = Math.min(point.offset() + Climate.quantizeCoord((float) offset), Climate.quantizeCoord(1.0F));

        return new Climate.Entry<>(
            new Climate.ParameterPoint(
                point.temperature(),
                point.humidity(),
                point.continentalness(),
                point.erosion(),
                point.depth(),
                point.weirdness(),
                total
            ),
            entry.value()
        );
    }
}
