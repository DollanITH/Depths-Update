package sayys.ccapi.platform.world;

import net.minecraft.entity.item.EntityFallingBlock;

/**
 * The damage of a falling block, which 1.12.2 fixes at 2 per block fallen, up to 40, for every falling block.
 * Implemented on {@link EntityFallingBlock} by a Mixin of the {@code height} module; without it, falling blocks
 * keep 1.12.2's damage.
 */
public interface FallingBlockDamage {
    /**
     * Sets the damage of the falling block.
     *
     * @param perBlock the damage per block fallen
     * @param max the most damage
     */
    void ccapi$setFallDamage(float perBlock, int max);

    /**
     * Sets the damage of a falling block, where the Mixin is applied.
     *
     * @param entity the falling block
     * @param perBlock the damage per block fallen
     * @param max the most damage
     */
    static void set(EntityFallingBlock entity, float perBlock, int max) {
        if (entity instanceof FallingBlockDamage damage) {
            damage.ccapi$setFallDamage(perBlock, max);
        }
    }
}
