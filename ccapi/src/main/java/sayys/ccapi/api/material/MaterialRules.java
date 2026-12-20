package sayys.ccapi.api.material;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.Dimensions;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of the material rules that decide the base stone of new chunks, such as deepslate, ore veins and the stone
 * of cave biomes.
 *
 * <p>Register rules during mod loading, at the latest in post-initialization. Each block of base stone
 * ({@link sayys.ccapi.api.generation.BaseStone}) is offered to the rules by {@link Stage}, then in registration order;
 * the first that answers decides it. Rules run before carving. Each can be switched off in the policy
 * ({@code ccapi:materials/<namespace>/<path>/enabled}).</p>
 *
 * <pre>{@code
 * MaterialRules.register(new ResourceLocation("examplemod", "marble_bands"), MaterialRules.Stage.CAVE_BIOMES,
 *     MaterialRule.ifTrue(MaterialCondition.biome(biome -> biome == MARBLE_CAVES),
 *         MaterialRule.ifTrue(MaterialCondition.noise3d(BANDS_ID, BANDS, 0.0, 0.4), MaterialRule.block(MARBLE))),
 *     Dimensions.of(0));
 * }</pre>
 */
public final class MaterialRules {
    private MaterialRules() {}

    /**
     * The stages of material rules, in the order they run, following the underground part of modern vanilla's
     * Overworld rule: ore veins, then the stone of cave biomes, then the layers of the dimension such as deepslate.
     */
    public enum Stage {
        /** Ore veins, which cross every other stone, as modern vanilla's copper and iron veins. */
        ORE_VEINS,
        /** The stone of cave biomes, as the sulfur and cinnabar bands of modern vanilla's sulfur caves. */
        CAVE_BIOMES,
        /** Layers of the whole dimension, as deepslate. */
        STRATA;

        /**
         * Returns the name shown to players.
         *
         * @return the name in lower case
         */
        public String getName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A registered rule.
     *
     * @param id the id, also used in the policy
     * @param stage the stage it runs in
     * @param dimensions the dimensions it applies to
     */
    public record Entry(ResourceLocation id, Stage stage, MaterialRule rule, Dimensions dimensions) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(stage, "stage");
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(dimensions, "dimensions");
        }

        /** Returns the mod that registered it: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a rule.
     *
     * @param id the id, unique among registered rules
     * @param stage the stage it runs in
     * @param dimensions the dimensions it applies to
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, Stage stage, MaterialRule rule, Dimensions dimensions) {
        Registries.MATERIAL_RULES.register(new Entry(id, stage, rule, dimensions));
    }

    /** Returns the registered rules in the order they run: by stage, within a stage by registration. */
    public static List<Entry> registered() {
        return Registries.MATERIAL_RULES.registered();
    }
}
