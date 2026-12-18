package sayys.depthsupdate.mixin.mod.extrautils2;

import net.minecraftforge.registries.IForgeRegistryEntry;
import net.minecraftforge.registries.IRegistryDelegate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.lang.reflect.Field;

/**
 * Cleanroom's MixPredicate retains the obfuscated a/c field names, while the
 * Extra Utilities 2 references are remapped to input/output in dev runs.
 */
@Mixin(targets = "com.rwtema.extrautils2.compatibility.CompatHelper112", remap = false)
public abstract class MixinCompatHelper112 {

    @Inject(method = "getPotionInput", at = @At("HEAD"), cancellable = true, remap = false)
    private static void depthsupdate$getPotionInput(@Coerce Object predicate,
            CallbackInfoReturnable<IForgeRegistryEntry.Impl<?>> cir) {
        cir.setReturnValue(depthsupdate$readPotion(predicate, "a", "input"));
    }

    @Inject(method = "getPotionOutput", at = @At("HEAD"), cancellable = true, remap = false)
    private static void depthsupdate$getPotionOutput(@Coerce Object predicate,
            CallbackInfoReturnable<IForgeRegistryEntry.Impl<?>> cir) {
        cir.setReturnValue(depthsupdate$readPotion(predicate, "c", "output"));
    }

    private static IForgeRegistryEntry.Impl<?> depthsupdate$readPotion(Object predicate,
            String obfuscatedName, String mappedName) {
        Field field;
        try {
            try {
                field = predicate.getClass().getDeclaredField(obfuscatedName);
            } catch (NoSuchFieldException ignored) {
                field = predicate.getClass().getDeclaredField(mappedName);
            }
            field.setAccessible(true);
            Object value = field.get(predicate);
            if (value instanceof IRegistryDelegate) {
                value = ((IRegistryDelegate<?>) value).get();
            }
            return (IForgeRegistryEntry.Impl<?>) value;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read potion mix predicate field " + obfuscatedName, e);
        }
    }
}
