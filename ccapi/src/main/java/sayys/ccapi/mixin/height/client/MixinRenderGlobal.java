package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Entities are drawn from the entity list of each visible render chunk's own section in extended worlds: the list
 * {@code renderEntities} reads, {@code getEntityLists()[pos.getY() / 16]}, is indexed by storage index, as the chunk
 * keeps its lists. Worlds of vanilla height keep vanilla's index.
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobal {
    @Shadow
    private WorldClient world;

    @Definition(
        id = "getEntityLists",
        method = "Lnet/minecraft/world/chunk/Chunk;getEntityLists()[Lnet/minecraft/util/ClassInheritanceMultiMap;"
    )
    @Expression("?.getEntityLists()[@(?)]")
    @ModifyExpressionValue(method = "renderEntities", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$renderedEntityList(int sectionY) {
        return HeightManager.get(this.world).sectionToStorageIndex(sectionY);
    }

    /** The world-border quad reaches the world's bottom and exclusive top. */
    @Redirect(
        method = "renderWorldBorder",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/BufferBuilder;pos(DDD)Lnet/minecraft/client/renderer/BufferBuilder;"
        ),
        require = 1
    )
    private BufferBuilder ccapi$worldBorderHeight(BufferBuilder buffer, double x, double y, double z) {
        HeightContext height = HeightManager.get(this.world);

        if (!height.isExtended()) {
            return buffer.pos(x, y, z);
        }

        if (y == 256.0D) {
            y = height.topY();
        } else if (y == 0.0D) {
            y = height.minY();
        }

        return buffer.pos(x, y, z);
    }
}
