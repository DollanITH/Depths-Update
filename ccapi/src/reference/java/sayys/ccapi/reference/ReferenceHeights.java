package sayys.ccapi.reference;

import java.util.Optional;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.HeightLayoutProvider;
import sayys.ccapi.api.height.HeightLayoutRequest;

/** The height of a reference world's Overworld, from the world's generator options. */
public class ReferenceHeights implements HeightLayoutProvider {
    /** The lowest Y the reference terrain is shaped for. */
    static final int LOWEST = -192;

    @Override
    public Optional<HeightLayout> layout(HeightLayoutRequest request) {
        if (request.dimensionId() != 0) {
            return Optional.empty();
        }

        ReferenceOptions options = ReferenceOptions.parse(request.generatorOptions());

        return options.vanilla()
            ? Optional.empty()
            : Optional.of(HeightLayout.of(options.minY(), options.topY() - options.minY()));
    }

    @Override
    public boolean supports(HeightLayout layout, HeightLayoutRequest request) {
        return request.dimensionId() != 0 || layout.minY() >= LOWEST;
    }
}
