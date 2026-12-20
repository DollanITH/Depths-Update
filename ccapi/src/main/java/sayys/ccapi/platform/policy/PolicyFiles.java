package sayys.ccapi.platform.policy;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyType;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.core.policy.PolicyText;

/**
 * The configuration files of the policy model in {@code config/ccapi/}: {@code global.cfg},
 * {@code worldtypes/<name>.cfg} and {@code dimensions/<id>.cfg}, and the generated {@code example.cfg}.
 */
public final class PolicyFiles {
    /** Name of the global file. */
    public static final String GLOBAL = "global.cfg";
    /** Directory of the world type files. */
    public static final String WORLD_TYPES = "worldtypes";
    /** Directory of the dimension files. */
    public static final String DIMENSIONS = "dimensions";
    /** Name of the generated example. */
    public static final String EXAMPLE = "example.cfg";

    private static final int COMMENT_WIDTH = 100;
    private static final Pattern ERROR_LINE = Pattern.compile(":(\\d+)'$");

    private PolicyFiles() {}

    /**
     * The values of all configuration files.
     *
     * @param global the global file
     * @param worldTypes the world type files, by world type name
     * @param dimensions the dimension files, by dimension id
     */
    public record Loaded(
        PolicyValues global,
        Map<String, PolicyValues> worldTypes,
        Map<Integer, PolicyValues> dimensions
    ) {
        /** No files. */
        public static final Loaded EMPTY = new Loaded(new PolicyValues(), Map.of(), Map.of());

        /** Copies the maps. */
        public Loaded {
            worldTypes = Map.copyOf(worldTypes);
            dimensions = Map.copyOf(dimensions);
        }

        /**
         * Returns the values of a world type file.
         *
         * @param name the world type name
         * @return the values, empty without a file
         */
        public PolicyValues worldType(String name) {
            return this.worldTypes.getOrDefault(name.toLowerCase(Locale.ROOT), new PolicyValues());
        }

        /**
         * Returns the values of a dimension file.
         *
         * @param dimensionId the dimension id
         * @return the values, empty without a file
         */
        public PolicyValues dimension(int dimensionId) {
            return this.dimensions.getOrDefault(dimensionId, new PolicyValues());
        }
    }

    /**
     * Reads every file of a directory. Missing files change nothing.
     *
     * @param directory {@code config/ccapi}
     * @param keys the registered keys
     * @param errors receives a message for every value that cannot be read
     * @return the values
     */
    public static Loaded load(File directory, Collection<PolicyKey<?>> keys, Consumer<String> errors) {
        Map<String, PolicyKey<?>> index = new HashMap<>();
        keys.forEach(key -> index.put(key.category() + "|" + key.name(), key));

        PolicyValues global = read(new File(directory, GLOBAL), index, errors);
        Map<String, PolicyValues> worldTypes = new HashMap<>();
        Map<Integer, PolicyValues> dimensions = new HashMap<>();

        for (File file : list(new File(directory, WORLD_TYPES))) {
            worldTypes.put(baseName(file).toLowerCase(Locale.ROOT), read(file, index, errors));
        }

        for (File file : list(new File(directory, DIMENSIONS))) {
            try {
                dimensions.put(Integer.parseInt(baseName(file)), read(file, index, errors));
            } catch (NumberFormatException e) {
                errors.accept(file + ": the name of a dimension file is its dimension id");
            }
        }

        return new Loaded(global, worldTypes, dimensions);
    }

    private static List<File> list(File directory) {
        File[] files = directory.listFiles((dir, name) -> name.endsWith(".cfg"));

        return files == null ? List.of() : Arrays.stream(files).sorted().toList();
    }

    private static String baseName(File file) {
        String name = file.getName();

        return name.substring(0, name.length() - ".cfg".length());
    }

    /**
     * Reads one file.
     *
     * @param file the file
     * @param index the registered keys by {@code category|name}
     * @param errors receives a message for every value that cannot be read
     * @return the values, empty if the file does not exist or is malformed
     */
    static PolicyValues read(File file, Map<String, PolicyKey<?>> index, Consumer<String> errors) {
        PolicyValues values = new PolicyValues();

        if (!file.isFile()) {
            return values;
        }

        Configuration config = parse(file, errors);

        if (config == null) {
            return values;
        }

        List<String> problems = new ArrayList<>();

        for (String categoryName : config.getCategoryNames()) {
            ConfigCategory category = config.getCategory(categoryName);

            for (Map.Entry<String, Property> entry : category.getValues().entrySet()) {
                PolicyKey<?> key = index.get(categoryName + "|" + entry.getKey());

                if (key == null) {
                    problems.add("unknown setting " + categoryName + "." + entry.getKey());
                    continue;
                }

                Property property = entry.getValue();

                if (key.isRanged()) {
                    List<String> entries = property.isList()
                        ? List.of(property.getStringList())
                        : List.of(property.getString());
                    PolicyText.readEntries(values, key, entries, problems);
                } else if (property.isList()) {
                    problems.add(key + " takes one value, not a list");
                } else {
                    PolicyText.readValue(values, key, property.getString(), problems);
                }
            }
        }

        problems.forEach(problem -> errors.accept(file + ": " + problem));

        return values;
    }

    /**
     * Parses a file without ever changing it. Forge's {@code Configuration(File)} renames a malformed file and writes
     * an empty one in its place; a pack's files must stay as they are, so a copy is parsed instead, through
     * {@code load()}, which reports the error rather than handling it that way.
     *
     * @param file the file
     * @param errors receives a message if the file is malformed
     * @return the parsed configuration, or {@code null} if the file cannot be read
     */
    private static @Nullable Configuration parse(File file, Consumer<String> errors) {
        Path copy = null;

        try {
            copy = Files.createTempFile("ccapi-policy", ".cfg");
            Configuration config = new Configuration(copy.toFile());
            Files.copy(file.toPath(), copy, StandardCopyOption.REPLACE_EXISTING);
            config.load();

            return config;
        } catch (IOException e) {
            errors.accept(file + ": cannot be read (" + e.getMessage() + ")");
        } catch (RuntimeException e) {
            Matcher line = ERROR_LINE.matcher(String.valueOf(e.getMessage()));
            String where = line.find() ? " line " + line.group(1) : "";
            String message = String.valueOf(e.getMessage()).replaceFirst(" in '.*$", "");
            errors.accept(file + where + ": " + message + "; the file is ignored until it is fixed");
        } finally {
            if (copy != null) {
                try {
                    Files.deleteIfExists(copy);
                } catch (IOException ignored) {
                    copy.toFile().deleteOnExit();
                }
            }
        }

        return null;
    }

    /**
     * Writes a {@code global.cfg} of comments only, which explain the files and set nothing.
     *
     * @param file the file to create
     * @throws UncheckedIOException if it cannot be written
     */
    public static void writeGuide(File file) {
        try {
            Files.writeString(file.toPath(), GUIDE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The comments of a new {@code global.cfg}: how the files work, without a setting. */
    private static final String GUIDE = """
        # Caves & Cliffs API: settings of every dimension of every world.
        #
        # This file has no settings yet, so it changes nothing. Copy the settings you want to change from example.cfg, which
        # lists every setting with its default and an explanation and is written again at every start. Only what you write
        # here changes; what you leave out keeps its default, or the value a mod such as Depths Update sets.
        #
        # More specific files beat this one: worldtypes/<name>.cfg (for example amplified.cfg) for the worlds of a type, and
        # dimensions/<id>.cfg (for example 0.cfg for the Overworld, -1.cfg for the Nether) for one dimension. Every file beats
        # what mods set in code.
        #
        # The files are read whenever a world starts. A world's height is fixed when the world is created; other settings
        # apply to chunks generated afterwards. In game, /ccapi policy <setting> shows a setting's value and where it
        # comes from.
        #
        # Example: keep the Overworld at vanilla height and switch off 1.12.2's ravines.
        #
        # ccapi {
        #     height {
        #         B:extended=false
        #     }
        #     features {
        #         B:ravines=false
        #     }
        # }
        """;

    /**
     * Writes the example of every registered key with its default and comment.
     *
     * @param file the example file, replaced
     * @param keys the registered keys
     */
    public static void writeExample(File file, Collection<PolicyKey<?>> keys) {
        writeExample(file, keys, key -> List.of());
    }

    /**
     * Writes the example of every registered key with its default, its comment and notes, such as the values mods
     * set for it.
     *
     * @param file the example file, replaced
     * @param keys the registered keys
     * @param notes the lines added to a key's comment
     */
    public static void writeExample(
        File file,
        Collection<PolicyKey<?>> keys,
        Function<PolicyKey<?>, List<String>> notes
    ) {
        if (file.exists() && !file.delete()) {
            return;
        }

        Configuration example = new Configuration(file);

        for (PolicyKey<?> key : keys) {
            writeDefault(example, key, notes.apply(key));
            example.setCategoryComment(key.id().getNamespace(), "Settings of " + key.id().getNamespace() + ".");
        }

        example.save();
    }

    /**
     * Deletes a generated folder and everything in it, if it exists.
     *
     * @param directory the folder
     */
    public static void deleteTree(File directory) {
        if (!directory.exists()) {
            return;
        }

        try (Stream<Path> paths = Files.walk(directory.toPath())) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Writes values into a file, keeping what else it holds.
     *
     * @param file the file
     * @param values the values
     * @param header the comment of every category written
     */
    public static void write(File file, PolicyValues values, String header) {
        Configuration config = new Configuration(file);

        for (PolicyKey<?> key : values.keys()) {
            writeValue(config, key, values);
            config.setCategoryComment(key.id().getNamespace(), header);
        }

        config.save();
    }

    /**
     * Prints the value a layer holds for a key, with its height ranges.
     *
     * @param key the key
     * @param values the layer's values
     * @param <T> the value type
     * @return the value and ranges, comma separated
     */
    public static <T> String print(PolicyKey<T> key, PolicyValues values) {
        List<String> entries = new ArrayList<>();
        values.value(key).ifPresent(value -> entries.add(key.type().print(value)));
        values.ranges(key).forEach(range -> entries.add(PolicyText.printRange(key, range)));

        return String.join(", ", entries);
    }

    private static <T> void writeValue(Configuration config, PolicyKey<T> key, PolicyValues values) {
        if (key.isRanged()) {
            List<String> entries = new ArrayList<>();
            values.value(key).ifPresent(value -> entries.add(key.type().print(value)));
            values.ranges(key).forEach(range -> entries.add(PolicyText.printRange(key, range)));
            Property property = config.get(key.category(), key.name(), new String[0], key.comment());
            property.set(entries.toArray(String[]::new));
        } else {
            values.value(key).ifPresent(value -> {
                Property property = config.get(
                    key.category(),
                    key.name(),
                    key.type().print(value),
                    key.comment(),
                    propertyType(key.type())
                );
                property.set(key.type().print(value));
            });
        }
    }

    private static <T> void writeDefault(Configuration example, PolicyKey<T> key, List<String> notes) {
        String text = key.type().print(key.defaultValue());
        StringBuilder comment = new StringBuilder(wrap(key.comment())).append('\n')
            .append(
                wrap(
                    "Values: "
                        + key.type().description()
                        + "."
                        + (key.isRanged()
                            ? " Entries of <fromY>..<toY>=<value> set height ranges; later entries win."
                            : "")
                )
            );

        for (String note : notes) {
            comment.append('\n').append(wrap(note));
        }

        if (key.isRanged()) {
            example.get(key.category(), key.name(), new String[]{text}, comment.toString());
        } else {
            example.get(key.category(), key.name(), text, comment.toString(), propertyType(key.type()));
        }
    }

    /** Breaks a comment into lines of at most {@value #COMMENT_WIDTH} characters, at spaces. */
    static String wrap(String text) {
        StringBuilder wrapped = new StringBuilder();
        int lineStart = 0;

        for (String word : text.split(" ")) {
            if (wrapped.length() > lineStart && wrapped.length() - lineStart + 1 + word.length() > COMMENT_WIDTH) {
                wrapped.append('\n');
                lineStart = wrapped.length();
            } else if (wrapped.length() > lineStart) {
                wrapped.append(' ');
            }

            wrapped.append(word);
        }

        return wrapped.toString();
    }

    private static Property.Type propertyType(PolicyType<?> type) {
        if (type == PolicyType.BOOLEAN) {
            return Property.Type.BOOLEAN;
        }

        if (type == PolicyType.INTEGER) {
            return Property.Type.INTEGER;
        }

        return type == PolicyType.DECIMAL ? Property.Type.DOUBLE : Property.Type.STRING;
    }
}
