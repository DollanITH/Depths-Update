package sayys.ccapi.api.placement;

import sayys.ccapi.api.Experimental;

/**
 * When and over which chunks a registered feature generates. 1.12.2's population lets a feature change 2x2 chunks;
 * modern vanilla's decoration 3x3, which large features such as geodes need.
 */
public enum FeatureReach {
    /** In 1.12.2's population of the chunk, over 2x2 chunks; small features keep their place among vanilla's decoration. */
    POPULATION,
    /**
     * Once the 8 chunks around the chunk are loaded, over 3x3 chunks, as modern vanilla. Its place against 1.12.2's
     * own population of the chunk is not fixed. Never loads or generates a chunk; a chunk at the edge of the loaded
     * world waits for its neighbours.
     */
    @Experimental
    REGION
}
