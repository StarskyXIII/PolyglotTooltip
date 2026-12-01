package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;

final class ImmersiveEngineeringNameResolver extends NamesIntegration.CheckedResolver {
    private final Method legacyName;
    private final Method getBullet;
    private final Method translationKey;

    ImmersiveEngineeringNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, modClass("blusunrize.immersiveengineering.common.items.ItemBullet"),
                modClass("blusunrize.immersiveengineering.api.tool.BulletHandler"));
    }

    ImmersiveEngineeringNameResolver(IntegrationGuard guard, Class<?> item, Class<?> handler)
            throws ReflectiveOperationException {
        super(guard, item::isInstance);
        legacyName = handler.getMethod("handleLeagcyNames", String.class);
        getBullet = handler.getMethod("getBullet", String.class);
        translationKey = getBullet.getReturnType().getMethod("getTranslationKey", ItemStack.class, String.class);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        if (stack.func_77952_i() != 2 || !stack.func_77942_o()) {
            return null;
        }
        String type = (String) legacyName.invoke(null, stack.func_77978_p().func_74779_i("bullet"));
        String base = "item.immersiveengineering.bullet." + type;
        Object bullet = getBullet.invoke(null, type);
        String key = (bullet == null ? base : translationKey.invoke(bullet, stack, base)) + ".name";
        return checkedKey(shown, primary.apply(key), key, dict);
    }
}
