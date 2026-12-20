package sayys.ccapi.api.biome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;

import sayys.ccapi.platform.registry.BiomeSetMatcher;
import sayys.ccapi.platform.registry.Registries;

/**
 * A set of biomes given by id, as objects, or by Forge biome dictionary type. It goes wherever the API takes a
 * {@code Predicate<Biome>}.
 *
 * <p>Ids and type names are looked up when the registries close, before the first server loads its worlds; a name that
 * resolves to nothing is logged and matches nothing. Unlike a lambda, a set can be printed, compared and written to a
 * file.</p>
 *
 * <pre>{@code
 * FeatureScope.dimensions(0).withBiomes(BiomeSet.of("minecraft:desert", "minecraft:mesa"));
 * MaterialCondition.biome(BiomeSet.ofTypeNames("SANDY"));
 * }</pre>
 */
public final class BiomeSet implements Predicate<Biome> {
    private final List<ResourceLocation> ids;
    private final List<Biome> biomes;
    private final List<BiomeDictionary.Type> types;
    private final List<String> typeNames;
    private final BiomeSetMatcher matcher;

    private BiomeSet(
        List<ResourceLocation> ids,
        List<Biome> biomes,
        List<BiomeDictionary.Type> types,
        List<String> typeNames
    ) {
        if (ids.isEmpty() && biomes.isEmpty() && types.isEmpty() && typeNames.isEmpty()) {
            throw new IllegalArgumentException("Name at least one biome or biome dictionary type");
        }

        for (String name : typeNames) {
            if (name.isBlank()) {
                throw new IllegalArgumentException("A biome dictionary type name is empty");
            }
        }

        this.ids = List.copyOf(ids);
        this.biomes = List.copyOf(biomes);
        this.types = List.copyOf(types);
        this.typeNames = typeNames.stream().map(name -> name.toUpperCase(Locale.ROOT)).toList();
        this.matcher = new BiomeSetMatcher(this.toString(), this.ids, this.biomes, this.types, this.typeNames);
        Registries.VALUE_SETS.track(this.matcher);
    }

    /**
     * Returns a set of biomes by id, such as {@code minecraft:desert}.
     *
     * @param ids the biome ids
     * @throws IllegalArgumentException if no id is given
     */
    public static BiomeSet of(String... ids) {
        return new BiomeSet(Arrays.stream(ids).map(ResourceLocation::new).toList(), List.of(), List.of(), List.of());
    }

    /**
     * Returns a set of biomes given as objects, for a mod's own biomes.
     *
     * @throws IllegalArgumentException if no biome is given
     */
    public static BiomeSet of(Biome... biomes) {
        return new BiomeSet(List.of(), List.of(biomes), List.of(), List.of());
    }

    /**
     * Returns a set of the biomes with at least one of some biome dictionary types.
     *
     * @throws IllegalArgumentException if no type is given
     */
    public static BiomeSet ofTypes(BiomeDictionary.Type... types) {
        return new BiomeSet(List.of(), List.of(), List.of(types), List.of());
    }

    /**
     * Returns a set of the biomes with at least one of some biome dictionary types, given by name ({@code SANDY},
     * ignoring case), so that types other mods add can be named before they exist.
     *
     * @throws IllegalArgumentException if no name is given or one is empty
     */
    public static BiomeSet ofTypeNames(String... typeNames) {
        return new BiomeSet(List.of(), List.of(), List.of(), List.of(typeNames));
    }

    /**
     * Reads a set as {@link #toString()} prints it: biome ids and {@code #}-prefixed biome dictionary type names,
     * separated by commas, such as {@code minecraft:desert, #SANDY}.
     *
     * @param text the printed set
     * @throws IllegalArgumentException if the text names nothing or a name is empty
     */
    public static BiomeSet parse(String text) {
        List<ResourceLocation> ids = new ArrayList<>();
        List<String> typeNames = new ArrayList<>();

        for (String part : text.split(",", -1)) {
            String name = part.trim();

            if (name.isEmpty()) {
                throw new IllegalArgumentException("Empty name in biome set: " + text);
            }

            if (name.startsWith("#")) {
                typeNames.add(name.substring(1));
            } else {
                ids.add(new ResourceLocation(name));
            }
        }

        return new BiomeSet(ids, List.of(), List.of(), typeNames);
    }

    /** Tests whether the set matches a biome. */
    @Override
    public boolean test(Biome biome) {
        return this.matcher.test(biome);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BiomeSet set
            && set.ids.equals(this.ids)
            && set.biomes.equals(this.biomes)
            && set.types.equals(this.types)
            && set.typeNames.equals(this.typeNames);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.ids, this.biomes, this.types, this.typeNames);
    }

    /**
     * Prints the set, such as {@code minecraft:desert, #SANDY}, with biome dictionary types after a {@code #}. A
     * biome given as an object prints by its registry name.
     *
     * @return the printed set
     */
    @Override
    public String toString() {
        return Stream.of(
            this.ids.stream().map(String::valueOf),
            this.biomes.stream().map(biome -> String.valueOf(biome.getRegistryName())),
            this.types.stream().map(type -> "#" + type.getName()),
            this.typeNames.stream().map(name -> "#" + name)
        ).flatMap(stream -> stream).collect(Collectors.joining(", "));
    }
}
