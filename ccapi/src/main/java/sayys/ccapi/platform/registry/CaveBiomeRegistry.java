package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.biome.BiomeSet;
import sayys.ccapi.api.biome.CaveBiomes;
import sayys.ccapi.api.biome.Climate;
import sayys.ccapi.api.biome.Climate.ParameterPoint;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyType;

/** The cave biomes behind {@link CaveBiomes}, per dimension, with the policy keys of each biome. */
public final class CaveBiomeRegistry extends Registry {
    /** Biome ids and {@code #} biome dictionary types, or nothing for any biome. */
    private static final PolicyType<Optional<BiomeSet>> SURFACE_BIOMES = PolicyType.of(
        "biomes or empty",
        value -> value.isBlank() ? Optional.empty() : Optional.of(BiomeSet.parse(value)),
        value -> value.map(BiomeSet::toString).orElse("")
    );

    private final Map<Integer, List<Climate.Entry<Biome>>> biomes = new ConcurrentHashMap<>();
    private final Map<Biome, Keys> keys = new ConcurrentHashMap<>();

    /** Creates an empty, open registry. */
    public CaveBiomeRegistry() {
        super("Cave biomes have to be registered before a server loads its worlds");
    }

    /**
     * Registers a cave biome of a dimension, declares its policy keys and enables 3D biomes in the dimension.
     *
     * @param dimensionId the dimension
     * @param biome the biome
     * @param parameters its climate
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if the biome has no registry name
     */
    public void register(int dimensionId, Biome biome, ParameterPoint parameters) {
        this.register(dimensionId, biome, parameters, Optional.empty());
    }

    /**
     * Registers a cave biome of a dimension that generates only under some surface biomes, declares its policy keys
     * and enables 3D biomes in the dimension.
     *
     * @param dimensionId the dimension
     * @param biome the biome
     * @param parameters its climate
     * @param surfaceBiomes the surface biomes it generates under, or empty for any
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if the biome has no registry name, or was registered with other surface biomes
     */
    public void register(int dimensionId, Biome biome, ParameterPoint parameters, Optional<BiomeSet> surfaceBiomes) {
        Objects.requireNonNull(biome, "biome");
        Objects.requireNonNull(parameters, "parameters");
        Objects.requireNonNull(surfaceBiomes, "surfaceBiomes");
        checkOpen();

        ResourceLocation name = biome.getRegistryName();

        if (name == null) {
            throw new IllegalArgumentException("Biome " + biome + " has no registry name");
        }

        Keys keys = this.keys.computeIfAbsent(biome, unused -> Keys.declare(name, surfaceBiomes));

        if (!keys.surfaceBiomes().defaultValue().equals(surfaceBiomes)) {
            throw new IllegalArgumentException(
                "Cave biome "
                    + name
                    + " is already registered under the surface biomes "
                    + SURFACE_BIOMES.print(keys.surfaceBiomes().defaultValue())
                    + ", not "
                    + SURFACE_BIOMES.print(surfaceBiomes)
            );
        }

        this.biomes.computeIfAbsent(dimensionId, unused -> new ArrayList<>())
            .add(new Climate.Entry<>(parameters, biome));
        Registries.BIOMES_3D.enable(dimensionId);
    }

    /**
     * Returns the cave biomes of a dimension, in registration order.
     *
     * @param dimensionId the dimension
     * @return the biomes with their climates
     */
    public List<Climate.Entry<Biome>> registered(int dimensionId) {
        List<Climate.Entry<Biome>> registered = this.biomes.get(dimensionId);

        return registered == null ? List.of() : List.copyOf(registered);
    }

    /**
     * Returns the key that switches a cave biome.
     *
     * @param biome the biome
     * @return the key, or {@code null} if the biome is not registered
     */
    public @Nullable PolicyKey<Boolean> key(Biome biome) {
        return keyOf(biome, Keys::enabled);
    }

    /**
     * Returns the key of a cave biome's offset.
     *
     * @param biome the biome
     * @return the key, or {@code null} if the biome is not registered
     */
    public @Nullable PolicyKey<Double> offsetKey(Biome biome) {
        return keyOf(biome, Keys::offset);
    }

    /**
     * Returns the key of the surface biomes a cave biome generates under.
     *
     * @param biome the biome
     * @return the key, or {@code null} if the biome is not registered
     */
    public @Nullable PolicyKey<Optional<BiomeSet>> surfaceBiomesKey(Biome biome) {
        return keyOf(biome, Keys::surfaceBiomes);
    }

    private <T> @Nullable PolicyKey<T> keyOf(Biome biome, Function<Keys, PolicyKey<T>> getter) {
        Keys found = this.keys.get(biome);

        return found == null ? null : getter.apply(found);
    }

    private record Keys(
        PolicyKey<Boolean> enabled,
        PolicyKey<Double> offset,
        PolicyKey<Optional<BiomeSet>> surfaceBiomes
    ) {
        static Keys declare(ResourceLocation name, Optional<BiomeSet> surfaceBiomes) {
            String path = "cave_biomes/" + name.getNamespace() + "/" + name.getPath() + "/";

            return new Keys(
                PolicyKeys.register(
                    PolicyKey.of(
                        new ResourceLocation(CCAPI.MOD_ID, path + "enabled"),
                        PolicyType.BOOLEAN,
                        true,
                        "Whether the cave biome " + name + " generates."
                    )
                ),
                PolicyKeys.register(
                    PolicyKey.of(
                        new ResourceLocation(CCAPI.MOD_ID, path + "offset"),
                        PolicyType.DECIMAL,
                        0.0,
                        "Makes the cave biome "
                            + name
                            + " rarer, from 0 to 1: added to the offset of its climate "
                            + "points, a penalty on its distance to every climate. 0 keeps the registering mod's placement; "
                            + "0.2 takes about a third of its space, 0.3 about three fifths."
                    )
                ),
                PolicyKeys.register(
                    PolicyKey.of(
                        new ResourceLocation(CCAPI.MOD_ID, path + "surface_biomes"),
                        SURFACE_BIOMES,
                        surfaceBiomes,
                        "The surface biomes the cave biome "
                            + name
                            + " generates under: biome ids and "
                            + "#-prefixed biome dictionary types, separated by commas; empty for any. Elsewhere the "
                            + "next nearest cave biome takes its place."
                    )
                )
            );
        }
    }
}
