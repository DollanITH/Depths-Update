package sayys.ccapi.platform.policy;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.policy.Policies;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.policy.UndergroundPolicyEvent;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.policy.PolicyResolver;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.registry.Registrations;

/**
 * Resolves and caches the policies of worlds from the code registrations and the configuration files.
 */
public final class PolicyManager {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Map<CacheKey, UndergroundPolicy> CACHE = new ConcurrentHashMap<>();
    private static final Map<Integer, Provided> PROVIDED = new ConcurrentHashMap<>();
    private static final ThreadLocal<Set<CacheKey>> RESOLVING = ThreadLocal.withInitial(HashSet::new);

    private static volatile PolicyFiles.@Nullable Loaded files;
    private static volatile int version;

    /** The folder of the copies of what mods set, under the policy directory. */
    public static final String DEFAULTS = "defaults";

    private PolicyManager() {}

    private record CacheKey(String worldType, int dimensionId, int minY, int height, boolean server) {}

    /**
     * Returns the directory of the policy files.
     *
     * @return {@code config/ccapi}
     */
    public static File directory() {
        return new File(Loader.instance().getConfigDir(), "ccapi");
    }

    /**
     * Creates the directory of the policy files once the game has loaded: imports the old settings of
     * {@code ccapi.cfg} into a new directory, creates the folders of world types and dimensions and a
     * {@code global.cfg} of comments only where none exists, and writes the example of every setting registered so far.
     * Nothing that exists is changed.
     */
    public static void prepare() {
        File directory = directory();

        if (!directory.exists()) {
            importLegacy(directory);
        }

        try {
            if (!directory.isDirectory() && !directory.mkdirs()) {
                LOGGER.warn("Could not create {}", directory);

                return;
            }

            new File(directory, PolicyFiles.WORLD_TYPES).mkdirs();
            new File(directory, PolicyFiles.DIMENSIONS).mkdirs();
            File global = new File(directory, PolicyFiles.GLOBAL);

            if (!global.exists()) {
                PolicyFiles.writeGuide(global);
            }

            writeGenerated(directory);
        } catch (RuntimeException e) {
            LOGGER.warn("Could not prepare {}", directory, e);
        }
    }

    /**
     * A layer of a world's policy.
     *
     * @param name where it comes from, as players read it: a file, or the scope of mods' registrations
     * @param values its values
     * @param code the registrations of mods behind it, or {@code null} for a file
     */
    public record Layer(String name, PolicyValues values, Policies.@Nullable Layer code) {
        /**
         * Describes where a key's value in this layer comes from: the file, or the mod that registered it.
         *
         * @param key the key
         * @return the description
         */
        public String source(PolicyKey<?> key) {
            return this.code == null ? this.name : modName(this.code.origin(key).orElse(null)) + " " + this.name;
        }
    }

    /** The name of a mod as its mod list shows it, or its id. */
    static String modName(@Nullable String modId) {
        if (modId == null) {
            return "a mod";
        }

        ModContainer mod = Loader.instance().getIndexedModList().get(modId);

        return mod == null ? modId : mod.getName();
    }

    /**
     * Returns the layers a world's policy resolves through, most specific first, for explaining where a value comes
     * from; overrides of {@link UndergroundPolicyEvent} are not among them.
     *
     * @param world the world
     * @return the layers
     */
    public static List<Layer> layers(World world) {
        PolicyFiles.Loaded loaded = files();
        int dimensionId = world.provider.getDimension();
        String worldType = world.getWorldType().getName();

        Provided provided = PROVIDED.getOrDefault(dimensionId, Provided.NONE);

        return List.of(
            new Layer("dimensions/" + dimensionId + ".cfg", loaded.dimension(dimensionId), null),
            new Layer("worldtypes/" + worldType + ".cfg", loaded.worldType(worldType), null),
            new Layer(PolicyFiles.GLOBAL, loaded.global(), null),
            new Layer(provided.description(), provided.values(), null),
            new Layer(
                "for this dimension",
                Policies.dimensionValues(dimensionId),
                Policies.dimensions().get(dimensionId)
            ),
            new Layer(
                "for this world type",
                Policies.worldTypeValues(worldType),
                Policies.worldTypes().get(worldType.toLowerCase(Locale.ROOT))
            ),
            new Layer("for every world", Policies.global().values(), Policies.global())
        );
    }

    /** Where mods registered values in code, the file a player would set them in, and the registrations. */
    private record Scope(String description, String file, Policies.Layer layer) {}

    private static List<Scope> scopes() {
        List<Scope> scopes = new ArrayList<>();
        scopes.add(new Scope("every world", PolicyFiles.GLOBAL, Policies.global()));
        Policies.worldTypes()
            .forEach(
                (name, layer) -> scopes.add(
                    new Scope("worlds of type " + name, PolicyFiles.WORLD_TYPES + "/" + name + ".cfg", layer)
                )
            );
        Policies.dimensions()
            .forEach(
                (dimensionId, layer) -> scopes.add(
                    new Scope("dimension " + dimensionId, PolicyFiles.DIMENSIONS + "/" + dimensionId + ".cfg", layer)
                )
            );

        return scopes;
    }

    /**
     * Writes what is generated for players to read, never read back: the example of every setting, with the
     * registration it belongs to and the values mods set for it, and per mod a copy of what it set, laid out as the policy files, under {@code defaults/}.
     */
    private static void writeGenerated(File directory) {
        List<Scope> scopes = scopes();
        Map<PolicyKey<?>, List<String>> notes = new HashMap<>();

        // On a registration's first setting, its switch; its other settings sit beside it in the file.
        for (Registrations.Registration registration : Registrations.all()) {
            if (!registration.keys().isEmpty()) {
                notes.computeIfAbsent(registration.keys().get(0), ignored -> new ArrayList<>())
                    .add(registration.describe());
            }
        }

        for (Scope scope : scopes) {
            PolicyValues values = scope.layer().values();

            for (PolicyKey<?> key : values.keys()) {
                String mod = scope.layer().origin(key).orElse(null);
                String value = PolicyFiles.print(key, values);
                notes.computeIfAbsent(key, ignored -> new ArrayList<>())
                    .add(
                        modName(mod)
                            + " sets "
                            + (value.isEmpty() ? "empty" : value)
                            + " for "
                            + scope.description()
                            + "; see defaults/"
                            + (mod == null ? "unknown" : mod)
                            + "/"
                            + scope.file()
                            + "."
                    );
            }
        }

        PolicyFiles.writeExample(
            new File(directory, PolicyFiles.EXAMPLE),
            PolicyKeys.registered(),
            key -> notes.getOrDefault(key, List.of())
        );
        writeDefaults(new File(directory, DEFAULTS), scopes);
    }

    /** Rewrites {@code defaults/}: per mod and scope, the values the mod registered, in the format of the policy files. */
    private static void writeDefaults(File defaults, List<Scope> scopes) {
        PolicyFiles.deleteTree(defaults);

        for (Scope scope : scopes) {
            PolicyValues values = scope.layer().values();
            Map<String, PolicyValues> byMod = new HashMap<>();

            for (PolicyKey<?> key : values.keys()) {
                copy(
                    key,
                    values,
                    byMod.computeIfAbsent(scope.layer().origin(key).orElse("unknown"), ignored -> new PolicyValues())
                );
            }

            byMod.forEach(
                (mod, modValues) -> PolicyFiles.write(
                    new File(new File(defaults, mod), scope.file()),
                    modValues,
                    "Set by "
                        + modName(mod)
                        + " in code for "
                        + scope.description()
                        + ". This file is never read and is written "
                        + "again at every start; copy a setting into config/ccapi/"
                        + scope.file()
                        + " to change it."
                )
            );
        }
    }

    private static <T> void copy(PolicyKey<T> key, PolicyValues from, PolicyValues to) {
        from.value(key).ifPresent(value -> to.set(key, value));

        for (PolicyValues.Range<T> range : from.ranges(key)) {
            to.setRange(key, range.fromY(), range.toY(), range.value());
        }
    }

    /**
     * Reads the configuration files and writes the example. Called before a server loads its worlds, after the
     * registries have closed.
     */
    public static void load() {
        File directory = directory();
        List<String> errors = new ArrayList<>();

        if (!directory.exists()) {
            importLegacy(directory);
        }

        PolicyFiles.Loaded loaded = PolicyFiles.load(directory, PolicyKeys.registered(), errors::add);

        errors.forEach(error -> LOGGER.error("Ignoring {}", error));

        try {
            if (directory.isDirectory() || directory.mkdirs()) {
                writeGenerated(directory);
            }
        } catch (RuntimeException e) {
            LOGGER.warn("Could not write {}", PolicyFiles.EXAMPLE, e);
        }

        files = loaded;
        CACHE.clear();
        version++;
        LOGGER.info(
            "Policy files read: global {}, world types {}, dimensions {}",
            loaded.global().isEmpty() ? "empty" : "set",
            loaded.worldTypes().keySet(),
            loaded.dimensions().keySet()
        );
    }

    /**
     * Writes the settings of the old categories of {@code ccapi.cfg} into the policy files, once.
     */
    private static void importLegacy(File directory) {
        List<String> errors = new ArrayList<>();
        PolicyImport.Imported imported = PolicyImport.read(
            new File(Loader.instance().getConfigDir(), "ccapi.cfg"),
            errors::add
        );

        errors.forEach(error -> LOGGER.warn("Not imported: {}", error));

        if (imported.isEmpty() || !directory.mkdirs()) {
            return;
        }

        String header = "Imported from ccapi.cfg.";

        if (!imported.global().isEmpty()) {
            PolicyFiles.write(new File(directory, PolicyFiles.GLOBAL), imported.global(), header);
        }

        imported.dimensions()
            .forEach(
                (dimensionId, values) -> PolicyFiles.write(
                    new File(new File(directory, PolicyFiles.DIMENSIONS), dimensionId + ".cfg"),
                    values,
                    header
                )
            );
        LOGGER.info(
            "Imported settings from ccapi.cfg into {}: global {}, dimensions {}",
            directory,
            imported.global(),
            imported.dimensions()
        );
    }

    /**
     * Sets the height settings a world type's {@link sayys.ccapi.api.height.HeightLayoutProvider} gave a dimension
     * of the running server, a layer between the configuration files and the registrations in code.
     *
     * @param dimensionId the dimension id
     * @param description where the values come from, for {@code /ccapi policy}
     * @param values the values
     */
    public static void provide(int dimensionId, String description, PolicyValues values) {
        PROVIDED.put(dimensionId, new Provided(description, values));
        CACHE.clear();
    }

    /** Forgets the files and resolved policies. Called when a server stops. */
    public static void reset() {
        files = null;
        PROVIDED.clear();
        CACHE.clear();
        version++;
    }

    /**
     * Returns a number that changes whenever the files are read again or forgotten, for caches.
     *
     * @return the version
     */
    public static int version() {
        return version;
    }

    private static PolicyFiles.Loaded files() {
        PolicyFiles.Loaded loaded = files;

        return loaded == null ? PolicyFiles.Loaded.EMPTY : loaded;
    }

    /**
     * Returns the policy of a world. Server worlds fire {@link UndergroundPolicyEvent} when their policy is first resolved
     * for their height.
     *
     * @param world the world
     * @return the policy
     */
    public static UndergroundPolicy get(World world) {
        HeightContext height = HeightManager.get(world);
        boolean server = world instanceof WorldServer;
        CacheKey key = new CacheKey(
            world.getWorldType().getName(),
            world.provider.getDimension(),
            height.minY(),
            height.height(),
            server
        );

        UndergroundPolicy cached = CACHE.get(key);

        if (cached != null) {
            return cached;
        }

        // The event runs outside the cache, so listeners may ask for policies themselves. Asked for the policy being
        // resolved, they get it without their own overrides.
        Set<CacheKey> resolving = RESOLVING.get();

        if (!server || !resolving.add(key)) {
            return server
                ? resolve(key, new PolicyValues())
                : CACHE.computeIfAbsent(key, ignored -> resolve(key, new PolicyValues()));
        }

        try {
            PolicyValues overrides = new PolicyValues();
            MinecraftForge.EVENT_BUS.post(new UndergroundPolicyEvent(world, overrides));
            UndergroundPolicy resolved = resolve(key, overrides);
            UndergroundPolicy previous = CACHE.putIfAbsent(key, resolved);

            return previous != null ? previous : resolved;
        } finally {
            resolving.remove(key);
        }
    }

    /**
     * Returns the policy of a dimension without a world at hand: the policy of its loaded server world if there is
     * one, otherwise one resolved for the running server's world type, without {@link UndergroundPolicyEvent}.
     *
     * @param dimensionId the dimension id
     * @return the policy
     */
    public static UndergroundPolicy get(int dimensionId) {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server == null ? null : server.getWorld(dimensionId);

        if (world != null && world.provider.getDimension() == dimensionId) {
            return get(world);
        }

        String worldType = serverWorldType();
        HeightContext height = HeightManager.get(dimensionId);

        return CACHE.computeIfAbsent(
            new CacheKey(worldType, dimensionId, height.minY(), height.height(), false),
            key -> resolve(key, new PolicyValues())
        );
    }

    /**
     * Returns the world type name of the running server, or an empty name without one.
     *
     * @return the name
     */
    public static String serverWorldType() {
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();

        return server == null || server.worlds.length == 0 || server.worlds[0] == null
            ? ""
            : server.worlds[0].getWorldType().getName();
    }

    /**
     * Returns the policy of a dimension for keys without height ranges, such as the {@code height} keys, which
     * have to be known before the dimension's height is.
     *
     * @param dimensionId the dimension id
     * @param worldType the world type's name
     * @return the policy; ranged keys take their whole-height value
     */
    public static UndergroundPolicy heights(int dimensionId, String worldType) {
        return CACHE.computeIfAbsent(
            new CacheKey(worldType, dimensionId, 0, 1, false),
            key -> resolve(key, new PolicyValues())
        );
    }

    /**
     * Returns the policy of a dimension for keys without height ranges, for the running server's world type.
     *
     * @param dimensionId the dimension id
     * @return the policy
     */
    public static UndergroundPolicy heights(int dimensionId) {
        return heights(dimensionId, serverWorldType());
    }

    private static UndergroundPolicy resolve(CacheKey key, PolicyValues overrides) {
        PolicyFiles.Loaded loaded = files();
        List<PolicyValues> sources = layers(
            overrides,
            loaded.dimension(key.dimensionId()),
            loaded.worldType(key.worldType()),
            loaded.global(),
            PROVIDED.getOrDefault(key.dimensionId(), Provided.NONE).values(),
            Policies.dimensionValues(key.dimensionId()),
            Policies.worldTypeValues(key.worldType()),
            Policies.global().values()
        );

        return PolicyResolver.resolve(sources, PolicyKeys.registered(), key.minY(), key.height());
    }

    /**
     * The layers of a world's policy, most specific first: the overrides of events, then every configuration file,
     * then the height a world type's provider gave the dimension, then every registration in code. Players' files
     * therefore always beat what mods set, which only sets defaults; within files, and within code, a dimension beats
     * its world type, which beats the global layer.
     */
    static List<PolicyValues> layers(
        PolicyValues overrides,
        PolicyValues dimensionFile,
        PolicyValues worldTypeFile,
        PolicyValues globalFile,
        PolicyValues provided,
        PolicyValues dimensionCode,
        PolicyValues worldTypeCode,
        PolicyValues globalCode
    ) {
        return List.of(
            overrides,
            dimensionFile,
            worldTypeFile,
            globalFile,
            provided,
            dimensionCode,
            worldTypeCode,
            globalCode
        );
    }

    /** Height settings a provider gave a dimension, and where they come from. */
    private record Provided(String description, PolicyValues values) {
        static final Provided NONE = new Provided("no height provider", new PolicyValues());
    }
}
