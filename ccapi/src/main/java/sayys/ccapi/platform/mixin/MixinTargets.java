package sayys.ccapi.platform.mixin;

import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

import net.minecraftforge.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.mixin.ToggledMixinPlugin;
import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Loads the target classes of the Mixins of every plugin based on {@link ToggledMixinPlugin}, to verify that every
 * injection applies.
 *
 * <p>Mixins apply when their target class loads, which for many targets only happens when a
 * specific block, entity or command is first used. With {@code verifyMixins} enabled every target is
 * loaded at startup, so a broken injection fails immediately.</p>
 */
public final class MixinTargets {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private MixinTargets() {}

    /**
     * Loads every recorded target class if verification is enabled in the configuration.
     * Classes are loaded without being initialized, which is enough for Mixins to apply.
     */
    public static void verifyIfEnabled() {
        if (!CCAPIConfig.DEBUG.verifyMixins) {
            return;
        }

        ClassLoader loader = MixinTargets.class.getClassLoader();
        Set<String> failed = new TreeSet<>();
        Set<String> absent = new TreeSet<>();
        int verified = 0;

        for (String target : ToggledMixinPlugin.recordedTargets()) {
            // Targets of mods that are not installed; their Mixins were skipped by the plugin.
            if (loader.getResource(resourceOf(target, FMLDeobfuscatingRemapper.INSTANCE::unmap)) == null) {
                absent.add(target);
                continue;
            }

            try {
                Class.forName(target, false, loader);
                verified++;
            } catch (ClassNotFoundException | LinkageError e) {
                failed.add(target);
                LOGGER.error("Mixin target {} failed to load", target, e);
            }
        }

        LOGGER.info(
            "Verified {} Mixin targets, {} failed{}, {} skipped as absent{}",
            verified,
            failed.size(),
            failed.isEmpty() ? "" : ": " + failed,
            absent.size(),
            absent.isEmpty() ? "" : ": " + absent
        );
    }

    /**
     * Returns the class file path of a target class as it is stored in its jar. Outside the development
     * environment Minecraft classes are stored under obfuscated names and only get their deobfuscated
     * names when they load.
     *
     * @param target the binary class name
     * @param unmap maps a deobfuscated internal class name to its stored one
     * @return the resource path of the class file
     */
    static String resourceOf(String target, UnaryOperator<String> unmap) {
        return unmap.apply(target.replace('.', '/')) + ".class";
    }
}
