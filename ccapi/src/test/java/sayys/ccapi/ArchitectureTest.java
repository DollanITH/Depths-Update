package sayys.ccapi;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Keeps the package layers of Caves & Cliffs API apart.
 *
 * <ul>
 *   <li>{@code core} is engine logic: it uses neither {@code platform}, nor Mixins, nor the mod's root classes.</li>
 *   <li>{@code platform} integrates with the game: it never refers to Mixin classes.</li>
 *   <li>{@code api} is the public surface: its public and protected signatures expose only {@code api} types,
 *       the JDK, Minecraft, Forge and the Mixin library. Its implementation may call into the engine, never into
 *       Mixin classes.</li>
 *   <li>{@code api.mixin} loads while Mixin reads its configurations, before mods are constructed: it depends on
 *       nothing of Caves &amp; Cliffs API outside {@code api}.</li>
 * </ul>
 */
class ArchitectureTest {
    private static final Path MAIN = Path.of("src/main/java/sayys/ccapi");
    private static final String PREFIX = "sayys.ccapi.";

    private static List<String> importsOf(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8)
                .stream()
                .filter(line -> line.startsWith("import "))
                .map(line -> line.substring("import ".length()).replace("static ", "").replace(";", "").trim())
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Set<String> violations(String layer, Predicate<String> forbidden) {
        Set<String> found = new TreeSet<>();

        // Relative paths resolve against the project directory, the working directory of Gradle tests.
        assertTrue(Files.isDirectory(MAIN), "tests must run from the project directory");

        try (Stream<Path> files = Files.walk(MAIN.resolve(layer))) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> {
                for (String imported : importsOf(file)) {
                    if (forbidden.test(imported)) {
                        found.add(MAIN.relativize(file).toString().replace('\\', '/') + " imports " + imported);
                    }
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        return found;
    }

    private static boolean isRootClass(String imported) {
        String rest = imported.substring(PREFIX.length());

        return !rest.contains(".");
    }

    @Test
    void coreDependsOnNoOuterLayer() {
        Set<String> found = violations(
            "core",
            imported -> imported.startsWith(PREFIX)
                && (imported.startsWith(PREFIX + "platform.")
                    || imported.startsWith(PREFIX + "mixin.")
                    || isRootClass(imported))
        );

        assertTrue(found.isEmpty(), "core must not depend on platform, Mixins or the mod root: " + found);
    }

    @Test
    void platformDoesNotReferToMixins() {
        Set<String> found = violations("platform", imported -> imported.startsWith(PREFIX + "mixin."));

        assertTrue(found.isEmpty(), "platform must not refer to Mixin classes: " + found);
    }

    @Test
    void apiDoesNotReferToMixins() {
        Set<String> found = violations("api", imported -> imported.startsWith(PREFIX + "mixin."));

        assertTrue(found.isEmpty(), "api must not refer to Mixin classes: " + found);
    }

    @Test
    void apiMixinDependsOnlyOnApi() {
        Set<String> found = violations(
            "api/mixin",
            imported -> imported.startsWith(PREFIX) && !imported.startsWith(PREFIX + "api.")
        );

        assertTrue(found.isEmpty(), "api.mixin must depend only on api: " + found);
    }

    @Test
    void apiSignaturesExposeOnlyApiTypes() throws ClassNotFoundException {
        List<String> found = new ArrayList<>();
        ClassLoader loader = ArchitectureTest.class.getClassLoader();

        for (String name : apiClassNames()) {
            Class<?> type = Class.forName(name, false, loader);

            if (!Modifier.isPublic(type.getModifiers())) {
                continue;
            }

            check(found, name + " supertype", type.getGenericSuperclass());

            for (Type supertype : type.getGenericInterfaces()) {
                check(found, name + " supertype", supertype);
            }

            for (Field field : type.getDeclaredFields()) {
                if (isExposed(field.getModifiers())) {
                    check(found, name + "#" + field.getName(), field.getGenericType());
                }
            }

            for (Method method : type.getDeclaredMethods()) {
                if (isExposed(method.getModifiers()) && !method.isSynthetic()) {
                    check(found, name + "#" + method.getName(), method.getGenericReturnType());

                    for (Type parameter : method.getGenericParameterTypes()) {
                        check(found, name + "#" + method.getName(), parameter);
                    }
                }
            }

            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                if (isExposed(constructor.getModifiers()) && !constructor.isSynthetic()) {
                    for (Type parameter : constructor.getGenericParameterTypes()) {
                        check(found, name + "#<init>", parameter);
                    }
                }
            }
        }

        assertTrue(found.isEmpty(), "api signatures expose internal types: " + found);
    }

    private static boolean isExposed(int modifiers) {
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
    }

    private static List<String> apiClassNames() {
        Path api = MAIN.resolve("api");

        try (Stream<Path> files = Files.walk(api)) {
            return files.filter(file -> file.toString().endsWith(".java") && !file.endsWith("package-info.java"))
                .map(
                    file -> PREFIX
                        + "api."
                        + api.relativize(file)
                            .toString()
                            .replace('\\', '.')
                            .replace('/', '.')
                            .replaceFirst("\\.java$", "")
                )
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void check(List<String> found, String where, Type type) {
        check(found, where, type, new HashSet<>());
    }

    /** Walks a type; {@code seen} stops self-referential bounds such as {@code E extends Enum<E>}. */
    private static void check(List<String> found, String where, Type type, Set<TypeVariable<?>> seen) {
        switch (type) {
            case null -> {
            }
            case Class<?> raw -> {
                Class<?> element = raw;

                while (element.isArray()) {
                    element = element.getComponentType();
                }

                String name = element.getName();

                if (name.startsWith("sayys.") && !name.startsWith(PREFIX + "api.")) {
                    found.add(where + " exposes " + name);
                }
            }
            case ParameterizedType parameterized -> {
                check(found, where, parameterized.getRawType(), seen);

                for (Type argument : parameterized.getActualTypeArguments()) {
                    check(found, where, argument, seen);
                }
            }
            case WildcardType wildcard -> {
                for (Type bound : wildcard.getUpperBounds()) {
                    check(found, where, bound, seen);
                }

                for (Type bound : wildcard.getLowerBounds()) {
                    check(found, where, bound, seen);
                }
            }
            case GenericArrayType array -> check(found, where, array.getGenericComponentType(), seen);
            case TypeVariable<?> variable when seen.add(variable) -> {
                for (Type bound : variable.getBounds()) {
                    if (bound != Object.class) {
                        check(found, where, bound, seen);
                    }
                }
            }
            default -> {
            }
        }
    }
}
