package sayys.ccapi.platform.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyType;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.core.policy.PolicyResolver;

class PolicyLayersTest {
    private static final PolicyKey<Boolean> EXTENDED = PolicyKey.of(
        new ResourceLocation("test", "height/extended"),
        PolicyType.BOOLEAN,
        false,
        ""
    );

    private static boolean resolve(
        PolicyValues dimensionFile,
        PolicyValues worldTypeFile,
        PolicyValues globalFile,
        PolicyValues dimensionCode,
        PolicyValues worldTypeCode,
        PolicyValues globalCode
    ) {
        return resolve(
            dimensionFile,
            worldTypeFile,
            globalFile,
            new PolicyValues(),
            dimensionCode,
            worldTypeCode,
            globalCode
        );
    }

    private static boolean resolve(
        PolicyValues dimensionFile,
        PolicyValues worldTypeFile,
        PolicyValues globalFile,
        PolicyValues provided,
        PolicyValues dimensionCode,
        PolicyValues worldTypeCode,
        PolicyValues globalCode
    ) {
        List<PolicyValues> layers = PolicyManager.layers(
            new PolicyValues(),
            dimensionFile,
            worldTypeFile,
            globalFile,
            provided,
            dimensionCode,
            worldTypeCode,
            globalCode
        );

        return PolicyResolver.resolve(layers, List.of(EXTENDED), -64, 384).get(EXTENDED);
    }

    private static PolicyValues with(boolean value) {
        PolicyValues values = new PolicyValues();
        values.set(EXTENDED, value);

        return values;
    }

    @Test
    void providedHeightLiesBetweenFilesAndCode() {
        PolicyValues none = new PolicyValues();

        assertEquals(false, resolve(none, none, with(false), with(true), none, none, none), "a file beats a provider");
        assertEquals(
            true,
            resolve(none, none, none, with(true), with(false), none, none),
            "a provider beats a mod's dimension"
        );
        assertEquals(
            true,
            resolve(none, none, none, with(true), none, none, none),
            "a provider sets what nothing else does"
        );
    }

    @Test
    void everyFileBeatsEveryRegistrationInCode() {
        PolicyValues none = new PolicyValues();

        assertEquals(
            false,
            resolve(none, none, with(false), with(true), none, none),
            "the global file beats a mod's dimension"
        );
        assertEquals(
            false,
            resolve(none, with(false), none, with(true), none, none),
            "a world type file beats a mod's dimension"
        );
        assertEquals(true, resolve(none, none, none, with(true), none, none), "a mod's registration is the default");
    }

    @Test
    void withinFilesAndWithinCodeTheMoreSpecificLayerWins() {
        PolicyValues none = new PolicyValues();

        assertEquals(true, resolve(with(true), none, with(false), none, none, none));
        assertEquals(false, resolve(none, none, none, with(false), with(true), with(true)));
    }
}
