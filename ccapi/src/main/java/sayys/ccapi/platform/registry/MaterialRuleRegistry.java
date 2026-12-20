package sayys.ccapi.platform.registry;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.policy.PolicyKeys;

/** The material rules behind {@link MaterialRules}, in stage order and, within a stage, in registration order. */
public final class MaterialRuleRegistry extends Registry {
    private final Map<ResourceLocation, MaterialRules.Entry> entries = new LinkedHashMap<>();
    private volatile List<MaterialRules.Entry> ordered = List.of();

    /** Creates an empty, open registry. */
    public MaterialRuleRegistry() {
        super("Material rules have to be registered before a server loads its worlds");
    }

    /**
     * Registers a rule, and its policy key.
     *
     * @param entry the rule
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a rule of the same id is registered
     */
    public synchronized void register(MaterialRules.Entry entry) {
        checkOpen();

        if (this.entries.containsKey(entry.id())) {
            throw new IllegalArgumentException("Material rule " + entry.id() + " is already registered");
        }

        this.entries.put(entry.id(), entry);
        PolicyKeys.register(PolicyKeys.materialEnabled(entry.id(), entry.stage()));
        // The sort is stable: within a stage, rules keep their registration order.
        this.ordered = this.entries.values().stream().sorted(Comparator.comparing(MaterialRules.Entry::stage)).toList();
    }

    /**
     * Returns the rules, in the order they apply.
     *
     * @return the rules
     */
    public List<MaterialRules.Entry> registered() {
        return this.ordered;
    }
}
