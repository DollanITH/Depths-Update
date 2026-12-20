package sayys.ccapi.platform.underground;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.underground.VanillaFeature;

class FeatureTogglesTest {
    @Test
    void everyFeatureHasExactlyOneEventType() {
        List<Optional<VanillaFeature>> mapped = new ArrayList<>();

        for (InitMapGenEvent.EventType type : InitMapGenEvent.EventType.values()) {
            mapped.add(FeatureToggles.of(type));
        }

        for (PopulateChunkEvent.Populate.EventType type : PopulateChunkEvent.Populate.EventType.values()) {
            mapped.add(FeatureToggles.of(type));
        }

        for (DecorateBiomeEvent.Decorate.EventType type : DecorateBiomeEvent.Decorate.EventType.values()) {
            mapped.add(FeatureToggles.of(type));
        }

        for (OreGenEvent.GenerateMinable.EventType type : OreGenEvent.GenerateMinable.EventType.values()) {
            mapped.add(FeatureToggles.of(type));
        }

        Set<VanillaFeature> features = EnumSet.noneOf(VanillaFeature.class);

        for (Optional<VanillaFeature> feature : mapped) {
            feature.ifPresent(present -> assertTrue(features.add(present), "mapped twice: " + present));
        }

        assertEquals(EnumSet.allOf(VanillaFeature.class), features);
    }
}
