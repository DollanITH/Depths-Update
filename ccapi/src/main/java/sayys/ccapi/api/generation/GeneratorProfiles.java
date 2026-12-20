package sayys.ccapi.api.generation;

import java.io.File;
import java.security.CodeSource;
import java.util.Map;

import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of {@link GeneratorProfile}s by generator class. A profile applies to the class and its subclasses; the
 * nearest registered class wins.
 *
 * <p>Register during mod loading, at the latest in post-initialization. A generator's own mod can also send its profile
 * as an IMC message in {@code InterModEnqueueEvent}, without compiling against Caves &amp; Cliffs API:</p>
 *
 * <pre>{@code
 * NBTTagCompound profile = new NBTTagCompound();
 * profile.setString("generator", "com.example.ExampleChunkGenerator");
 * profile.setBoolean("fills_depth", true);
 * profile.setBoolean("places_bedrock", true);
 * profile.setBoolean("runs_underground", false);
 * FMLInterModComms.sendMessage("ccapi", "generator_profile", profile);
 * }</pre>
 *
 * <p>When two mods register a profile for the same class, the mod whose jar holds the class wins, otherwise the
 * first.</p>
 */
@Experimental
public final class GeneratorProfiles {
    private GeneratorProfiles() {}

    /**
     * Registers the profile of a generator class, on behalf of the mod being loaded.
     *
     * @param generator the generator class; the profile also applies to its subclasses
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(Class<? extends IChunkGenerator> generator, GeneratorProfile profile) {
        ModContainer registrant = Loader.instance().activeModContainer();

        Registries.GENERATOR_PROFILES.register(
            generator,
            profile,
            registrant != null ? registrant.getModId() : "unknown",
            owns(registrant, generator)
        );
    }

    /**
     * Returns the profile that applies to a generator class: its own, else its nearest registered superclass's, else
     * {@link GeneratorProfile#NONE}.
     */
    public static GeneratorProfile of(Class<?> generator) {
        return Registries.GENERATOR_PROFILES.of(generator);
    }

    /** Returns the profile that applies to a generator. */
    public static GeneratorProfile of(IChunkGenerator generator) {
        return of(generator.getClass());
    }

    /** Returns the profile of a server world's generator; {@link GeneratorProfile#NONE} for client worlds. */
    public static GeneratorProfile of(World world) {
        return world.getChunkProvider() instanceof ChunkProviderServer provider
            ? of(provider.chunkGenerator)
            : GeneratorProfile.NONE;
    }

    /** Returns the registered profiles by generator class, in the order of registration. */
    public static Map<Class<?>, GeneratorProfile> registered() {
        return Registries.GENERATOR_PROFILES.registered();
    }

    /** Whether a mod's jar or directory holds a class. */
    private static boolean owns(@Nullable ModContainer mod, Class<?> type) {
        if (mod == null || mod.getSource() == null) {
            return false;
        }

        try {
            CodeSource source = type.getProtectionDomain().getCodeSource();

            return source != null
                && source.getLocation() != null
                && new File(source.getLocation().toURI()).getCanonicalFile().equals(mod.getSource().getCanonicalFile());
        } catch (Exception e) {
            return false;
        }
    }
}
