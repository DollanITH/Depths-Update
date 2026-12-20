package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;

/**
 * The matching behind {@link sayys.ccapi.api.biome.BiomeSet}: a biome matches if it is one of the set's biomes,
 * named or given, or has one of its biome dictionary types.
 */
public final class BiomeSetMatcher implements ValueSets.Resolvable {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final String description;
    private final List<ResourceLocation> ids;
    private final List<Biome> biomes;
    private final List<BiomeDictionary.Type> types;
    private final List<String> typeNames;
    private volatile @Nullable Resolved resolved;

    /**
     * Creates the matcher of a set.
     *
     * @param description the set as printed, for messages
     * @param ids the biome ids
     * @param biomes the biomes given as objects
     * @param types the biome dictionary types given as objects
     * @param typeNames the biome dictionary types given by name
     */
    public BiomeSetMatcher(
        String description,
        List<ResourceLocation> ids,
        List<Biome> biomes,
        List<BiomeDictionary.Type> types,
        List<String> typeNames
    ) {
        this.description = description;
        this.ids = List.copyOf(ids);
        this.biomes = List.copyOf(biomes);
        this.types = List.copyOf(types);
        this.typeNames = List.copyOf(typeNames);
    }

    /**
     * Tests a biome. Before the names are resolved, they are looked up on every call.
     *
     * @param biome the biome
     * @return {@code true} if the set matches it
     */
    public boolean test(Biome biome) {
        Resolved current = this.resolved;

        return (current != null ? current : this.compute(false)).test(biome);
    }

    @Override
    public void resolve() {
        if (this.resolved == null) {
            this.resolved = this.compute(true);
        }
    }

    private Resolved compute(boolean report) {
        Set<Biome> matched = Collections.newSetFromMap(new IdentityHashMap<>());
        matched.addAll(this.biomes);

        for (ResourceLocation id : this.ids) {
            Biome biome = Biome.REGISTRY.containsKey(id) ? Biome.REGISTRY.getObject(id) : null;

            if (biome != null) {
                matched.add(biome);
            } else if (report) {
                LOGGER.warn("Biome set {}: no biome {}; it matches nothing", this.description, id);
            }
        }

        List<BiomeDictionary.Type> allTypes = new ArrayList<>(this.types);

        for (String name : this.typeNames) {
            BiomeDictionary.Type type = BiomeDictionary.Type.getAll()
                .stream()
                .filter(candidate -> candidate.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);

            if (type != null) {
                allTypes.add(type);
            } else if (report) {
                LOGGER.warn("Biome set {}: no biome dictionary type {}; it matches nothing", this.description, name);
            }
        }

        return new Resolved(matched, allTypes.toArray(BiomeDictionary.Type[]::new));
    }

    private record Resolved(Set<Biome> biomes, BiomeDictionary.Type[] types) {
        boolean test(Biome biome) {
            if (this.biomes.contains(biome)) {
                return true;
            }

            for (BiomeDictionary.Type type : this.types) {
                if (BiomeDictionary.hasType(biome, type)) {
                    return true;
                }
            }

            return false;
        }
    }
}
