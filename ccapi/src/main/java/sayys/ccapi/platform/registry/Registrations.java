package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.biome.BiomeOverlays;
import sayys.ccapi.api.carver.Carvers;
import sayys.ccapi.api.carver.CarvingGuards;
import sayys.ccapi.api.density.UndergroundDensity;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.generation.PrimerProcessors;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.placement.HostStones;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.util.BlockSet;

/**
 * Every registration with an id, in one form for players to read: what it is, who registered it, where it applies and
 * which settings belong to it. The registry dump, {@code example.cfg} and {@code /ccapi policy} show them.
 */
public final class Registrations {
    private Registrations() {}

    /** The kinds of registration, in the order they are listed. */
    public enum Kind {
        PLACED_FEATURE("placed feature", "placed features"),
        MATERIAL_RULE("material rule", "material rules"),
        CARVER("carver", "carvers"),
        DENSITY_FUNCTION("density function", "density functions"),
        AQUIFER("aquifer", "aquifers"),
        PRIMER_PROCESSOR("primer processor", "primer processors"),
        BIOME_OVERLAY("biome overlay", "biome overlays"),
        CARVING_GUARD("carving guard", "carving guards"),
        BASE_STONE("base stone", "base stones"),
        HOST_STONE("host stone", "host stones");

        private final String singular;
        private final String plural;

        Kind(String singular, String plural) {
            this.singular = singular;
            this.plural = plural;
        }

        /**
         * Returns the kind's name for one registration.
         *
         * @return the name, lowercase
         */
        public String singular() {
            return this.singular;
        }

        /**
         * Returns the kind's name for several registrations, as the registry dump's section.
         *
         * @return the name, lowercase
         */
        public String plural() {
            return this.plural;
        }
    }

    /**
     * One registration.
     *
     * @param kind what it is
     * @param id its id
     * @param dimensions the dimensions it applies in
     * @param scope where it applies, for players: its dimensions and what else limits it
     * @param details what else the registration says, as {@code name=value} pairs, or empty
     * @param keys the settings that belong to it
     */
    public record Registration(
        Kind kind,
        ResourceLocation id,
        Dimensions dimensions,
        String scope,
        String details,
        List<PolicyKey<?>> keys
    ) {
        /** Validates the arguments and copies the keys. */
        public Registration {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(dimensions, "dimensions");
            Objects.requireNonNull(scope, "scope");
            Objects.requireNonNull(details, "details");
            keys = List.copyOf(keys);
        }

        /**
         * Returns the mod that registered it: its id's namespace.
         *
         * @return the mod id
         */
        public String owner() {
            return this.id.getNamespace();
        }

        /**
         * Tests whether it applies in a world's dimension, before what else limits it.
         *
         * @param world the world
         * @return whether its dimensions contain the world
         */
        public boolean appliesIn(World world) {
            return this.dimensions.contains(world);
        }

        /**
         * Describes it in a sentence, such as {@code "The primer processor undergroundrivers:rivers, registered by
         * undergroundrivers for all dimensions."}.
         *
         * @return the sentence
         */
        public String describe() {
            return "The "
                + this.kind.singular()
                + " "
                + this.id
                + ", registered by "
                + this.owner()
                + " for "
                + this.scope
                + ".";
        }
    }

    /**
     * Returns every registration, by kind and then in the order of registration.
     *
     * @return the registrations
     */
    public static List<Registration> all() {
        List<Registration> all = new ArrayList<>();
        Dimensions everywhere = Dimensions.all();

        for (PlacedFeatures.Entry entry : PlacedFeatures.registered()) {
            ResourceLocation id = entry.id();
            all.add(
                new Registration(
                    Kind.PLACED_FEATURE,
                    id,
                    entry.scope().dimensions(),
                    entry.scope().toString(),
                    "step=" + entry.step() + " reach=" + entry.reach(),
                    registeredOf(
                        PolicyKeys.placement(id),
                        PolicyKeys.placementCount(id),
                        PolicyKeys.placementRarity(id),
                        PolicyKeys.placementMinY(id),
                        PolicyKeys.placementMaxY(id)
                    )
                )
            );
        }

        for (MaterialRules.Entry entry : MaterialRules.registered()) {
            all.add(
                new Registration(
                    Kind.MATERIAL_RULE,
                    entry.id(),
                    entry.dimensions(),
                    entry.dimensions().toString(),
                    "stage=" + entry.stage(),
                    registeredOf(PolicyKeys.materialEnabled(entry.id()))
                )
            );
        }

        for (Carvers.Entry entry : Carvers.registered()) {
            ResourceLocation id = entry.id();
            all.add(
                new Registration(
                    Kind.CARVER,
                    id,
                    entry.scope().dimensions(),
                    entry.scope().toString(),
                    "index=" + entry.index(),
                    registeredOf(
                        PolicyKeys.carverEnabled(id),
                        PolicyKeys.carverProbability(id),
                        PolicyKeys.carverMinY(id),
                        PolicyKeys.carverMaxY(id)
                    )
                )
            );
        }

        for (UndergroundDensity.Entry entry : UndergroundDensity.registered()) {
            all.add(
                new Registration(
                    Kind.DENSITY_FUNCTION,
                    entry.id(),
                    entry.dimensions(),
                    entry.dimensions().toString(),
                    "kind=" + entry.kind(),
                    List.of(entry.key())
                )
            );
        }

        for (UndergroundDensity.Aquifer aquifer : UndergroundDensity.aquifers()) {
            all.add(
                new Registration(
                    Kind.AQUIFER,
                    aquifer.id(),
                    aquifer.dimensions(),
                    aquifer.dimensions().toString(),
                    "",
                    List.of()
                )
            );
        }

        for (PrimerProcessors.Entry entry : PrimerProcessors.registered()) {
            String heights = entry.height() == PrimerProcessors.Height.EVERY_HEIGHT
                ? "at every height"
                : "where extended below y = 0";
            all.add(
                new Registration(
                    Kind.PRIMER_PROCESSOR,
                    entry.id(),
                    entry.dimensions(),
                    entry.dimensions() + ", " + heights,
                    "phase=" + entry.phase() + " height=" + entry.height(),
                    List.of(entry.key())
                )
            );
        }

        for (BiomeOverlays.Entry entry : BiomeOverlays.registered()) {
            all.add(
                new Registration(
                    Kind.BIOME_OVERLAY,
                    entry.id(),
                    entry.dimensions(),
                    entry.dimensions().toString(),
                    "",
                    List.of(entry.key())
                )
            );
        }

        for (CarvingGuards.Entry entry : CarvingGuards.registered()) {
            all.add(
                new Registration(
                    Kind.CARVING_GUARD,
                    entry.id(),
                    entry.dimensions(),
                    entry.dimensions().toString(),
                    "",
                    List.of(entry.key())
                )
            );
        }

        for (BaseStone.Entry entry : BaseStone.registered()) {
            all.add(
                new Registration(
                    Kind.BASE_STONE,
                    entry.id(),
                    everywhere,
                    everywhere.toString(),
                    printed("matches", entry.matcher()),
                    List.of()
                )
            );
        }

        for (HostStones.Host host : HostStones.registered()) {
            String variants = host.variant() instanceof OreVariantMap map ? "variants=[" + map + "]" : "";
            String details = String.join(
                " ",
                Stream.of(printed("host", host.host()), variants).filter(part -> !part.isEmpty()).toList()
            );
            all.add(
                new Registration(Kind.HOST_STONE, host.id(), everywhere, everywhere.toString(), details, List.of())
            );
        }

        return List.copyOf(all);
    }

    /**
     * Returns the registration a setting belongs to.
     *
     * @param key the setting
     * @return the registration, empty for settings of no registration
     */
    public static Optional<Registration> of(PolicyKey<?> key) {
        return all().stream().filter(registration -> registration.keys().contains(key)).findFirst();
    }

    /** A block test as {@code name=[set]} if it is a {@link BlockSet}, which prints; empty for a lambda. */
    private static String printed(String name, Predicate<IBlockState> test) {
        return test instanceof BlockSet set ? name + "=[" + set + "]" : "";
    }

    /** The keys among the candidates that were registered: a feature without a count has no count setting. */
    private static List<PolicyKey<?>> registeredOf(PolicyKey<?>... candidates) {
        Collection<PolicyKey<?>> registered = PolicyKeys.registered();

        return Stream.of(candidates).filter(registered::contains).toList();
    }
}
