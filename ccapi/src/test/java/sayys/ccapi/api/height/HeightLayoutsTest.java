package sayys.ccapi.api.height;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.policy.Policies;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.util.BlockSpec;
import sayys.ccapi.core.HeightRequest;
import sayys.ccapi.core.policy.PolicyResolver;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.registry.PolicyLayers;

class HeightLayoutsTest {
    private static final int DIMENSION = 4711;

    private static UndergroundPolicy policy(PolicyValues... sources) {
        return PolicyResolver.resolve(List.of(sources), PolicyKeys.registered(), 0, 1);
    }

    @Test
    void registrationsSetTheDimensionLayer() {
        HeightLayouts.register(DIMENSION, HeightLayout.MODERN_OVERWORLD);
        HeightLayouts.registerDepthFill(
            DIMENSION,
            DepthFill.extend(new BlockSpec("minecraft:netherrack", BlockSpec.NO_META))
        );

        PolicyValues code = Policies.dimensionValues(DIMENSION);

        assertEquals(
            Optional.of(HeightRequest.of(HeightLayout.MODERN_OVERWORLD, -128)),
            HeightManager.fromPolicy(policy(code))
        );
        assertEquals(Optional.of(DepthFill.Mode.EXTEND), code.value(PolicyKeys.DEPTH_FILL));
        assertEquals(
            Optional.of(Optional.of(new BlockSpec("minecraft:netherrack", BlockSpec.NO_META))),
            code.value(PolicyKeys.DEPTH_FILL_BLOCK)
        );

        PolicyValues config = new PolicyValues();
        config.set(PolicyKeys.MIN_Y, -128);

        assertEquals(-128, HeightManager.fromPolicy(policy(config, code)).orElseThrow().minY());
        assertEquals(Optional.empty(), HeightManager.fromPolicy(policy(new PolicyValues())));
    }

    @Test
    void policyLayersTakeNoValueOnceClosed() {
        PolicyLayers layers = new PolicyLayers();

        layers.checkWritable();
        layers.close();

        assertThrows(IllegalStateException.class, layers::checkWritable);
    }
}
