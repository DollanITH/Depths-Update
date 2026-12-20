package sayys.ccapi.api.mixin;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import sayys.ccapi.api.CCAPI;

/**
 * Base of Mixin configuration plugins: applies a Mixin only when its target is present and its toggle is enabled.
 *
 * <p>Mixin creates plugins with their no-argument constructor before mods are constructed.</p>
 */
public abstract class ToggledMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);
    private static final Set<String> TARGETS = new ConcurrentSkipListSet<>();

    /** Creates a plugin; Mixin calls it. */
    protected ToggledMixinPlugin() {}

    /** Returns the toggles of the Mixins of this plugin's configuration. */
    protected abstract MixinToggles toggles();

    /**
     * Tests whether the classes a Mixin patches are present, for Mixins of optional mods or of code
     * that other mods replace. Present by default.
     *
     * @param mixinClassName the fully qualified Mixin class name
     * @return {@code true} if the Mixin can apply
     */
    protected boolean isTargetPresent(String mixinClassName) {
        return true;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!isTargetPresent(mixinClassName)) {
            return false;
        }

        boolean enabled = toggles().isEnabled(mixinClassName);

        if (!enabled) {
            LOGGER.info("Mixin {} disabled by configuration", mixinClassName);
        }

        return enabled;
    }

    /**
     * Returns the target classes of all Mixins that plugins of this class applied, for {@code Verify Mixins}.
     *
     * @return the binary class names, sorted
     */
    public static Set<String> recordedTargets() {
        return Collections.unmodifiableSet(TARGETS);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        myTargets.forEach(target -> TARGETS.add(target.replace('/', '.')));
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
