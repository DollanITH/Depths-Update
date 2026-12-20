package sayys.ccapi.platform.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;

class MixinTargetsTest {
    @Test
    void developmentClassesAreStoredUnderTheirNames() {
        assertEquals(
            "net/minecraft/world/World.class",
            MixinTargets.resourceOf("net.minecraft.world.World", UnaryOperator.identity())
        );
    }

    @Test
    void obfuscatedClassesAreStoredUnderTheirObfuscatedNames() {
        UnaryOperator<String> unmap = name -> name.equals("net/minecraft/world/World") ? "amu" : name;

        assertEquals("amu.class", MixinTargets.resourceOf("net.minecraft.world.World", unmap));
        assertEquals(
            "meldexun/nothirium/util/Direction$1.class",
            MixinTargets.resourceOf("meldexun.nothirium.util.Direction$1", unmap)
        );
    }
}
