package sayys.ccapi.api.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.world.gen.IChunkGenerator;
import org.junit.jupiter.api.Test;

import sayys.ccapi.platform.registry.GeneratorProfileRegistry;

class GeneratorProfilesTest {
    private static final GeneratorProfile DEPTH = GeneratorProfile.builder().fillsDepth(true).build();
    private static final GeneratorProfile ALL = GeneratorProfile.builder()
        .fillsDepth(true)
        .placesBedrock(true)
        .runsUnderground(true)
        .build();

    /** JUnit creates the test class anew for each test, so each test has a registry of its own. */
    private GeneratorProfileRegistry profiles = new GeneratorProfileRegistry();

    @Test
    void builderDeclaresNothingByDefault() {
        GeneratorProfile profile = GeneratorProfile.builder().build();

        assertFalse(profile.fillsDepth());
        assertFalse(profile.placesBedrock());
        assertFalse(profile.runsUnderground());
        assertEquals(GeneratorProfile.NONE, profile);
        assertNotEquals(GeneratorProfile.NONE, DEPTH);
    }

    @Test
    void surfaceIsDeclaredByAFactory() {
        GeneratorProfile profile = GeneratorProfile.builder().surface(world -> (x, z) -> 64).build();

        assertTrue(profile.hasSurface());
        assertFalse(GeneratorProfile.NONE.hasSurface());
        assertNotEquals(GeneratorProfile.NONE, profile);
    }

    @Test
    void unregisteredGeneratorsHaveNoProfile() {
        assertEquals(GeneratorProfile.NONE, this.profiles.of(Base.class));
    }

    @Test
    void subclassesTakeTheProfileOfTheNearestRegisteredClass() {
        this.profiles.register(Base.class, DEPTH, "base", true);
        assertEquals(DEPTH, this.profiles.of(Child.class));
        assertEquals(DEPTH, this.profiles.of(GrandChild.class));

        this.profiles.register(Child.class, ALL, "child", true);
        assertEquals(DEPTH, this.profiles.of(Base.class));
        assertEquals(ALL, this.profiles.of(Child.class));
        assertEquals(ALL, this.profiles.of(GrandChild.class));
    }

    @Test
    void generatorsOwnModReplacesAnotherRegistration() {
        this.profiles.register(Base.class, DEPTH, "addon", false);
        this.profiles.register(Base.class, ALL, "generator", true);

        assertEquals(ALL, this.profiles.of(Base.class));
    }

    @Test
    void otherModsCannotReplaceARegistration() {
        this.profiles.register(Base.class, DEPTH, "generator", true);
        this.profiles.register(Base.class, ALL, "addon", false);
        assertEquals(DEPTH, this.profiles.of(Base.class));

        this.profiles = new GeneratorProfileRegistry();
        this.profiles.register(Base.class, DEPTH, "first", false);
        this.profiles.register(Base.class, ALL, "second", false);
        assertEquals(DEPTH, this.profiles.of(Base.class));
    }

    @Test
    void registeredListsTheProfilesInOrder() {
        this.profiles.register(Child.class, ALL, "child", true);
        this.profiles.register(Base.class, DEPTH, "base", true);

        assertEquals(List.of(Child.class, Base.class), List.copyOf(this.profiles.registered().keySet()));
        assertTrue(this.profiles.registered().containsValue(ALL));
    }

    @Test
    void registrationClosesBeforeServersLoad() {
        this.profiles.close();

        assertThrows(IllegalStateException.class, () -> this.profiles.register(Base.class, DEPTH, "late", true));
    }

    private abstract static class Base implements IChunkGenerator {}

    private abstract static class Child extends Base {}

    private abstract static class GrandChild extends Child {}
}
