package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;

final class AlchemistryNameResolver extends NamesIntegration.CheckedResolver {
    private final Object registry;
    private final Method keys;
    private final Method get;
    private final Method getName;

    AlchemistryNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, Class.forName("al132.alchemistry.items.ItemElementIngot"),
                Class.forName("al132.alchemistry.chemistry.ElementRegistry"));
    }

    AlchemistryNameResolver(IntegrationGuard guard, Class<?> ingot, Class<?> registryType)
            throws ReflectiveOperationException {
        super(guard, ingot::isInstance);
        registry = registryType.getField("INSTANCE").get(null);
        keys = registryType.getMethod("keys");
        get = registryType.getMethod("get", int.class);
        getName = get.getReturnType().getMethod("getName");
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        int meta = stack.func_77960_j();
        int index = ((Set<?>) keys.invoke(registry)).contains(meta) ? meta : 1;
        Object element = get.invoke(registry, index);
        if (element == null) {
            return null;
        }
        String key = "item.alchemistry:ingot_" + getName.invoke(element) + ".name";
        return checkedKey(shown, primary.apply(key), key, dict);
    }
}
