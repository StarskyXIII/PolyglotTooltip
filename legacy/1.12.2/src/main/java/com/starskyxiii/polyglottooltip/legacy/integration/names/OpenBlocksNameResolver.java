package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;

final class OpenBlocksNameResolver extends NamesIntegration.CheckedResolver {
    private final Class<?> trophyItem;
    private final Method getTrophy;
    private final Method translationKey;
    private final Method getChar;
    private final int defaultIndex;

    OpenBlocksNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this(guard, modClass("openblocks.common.item.ItemTrophyBlock"), modClass("openblocks.common.item.ItemGlyph"));
    }

    OpenBlocksNameResolver(IntegrationGuard guard, Class<?> trophy, Class<?> glyph) throws ReflectiveOperationException {
        super(guard, item -> trophy.isInstance(item) || glyph.isInstance(item));
        trophyItem = trophy;
        getTrophy = trophy.getMethod("getTrophy", ItemStack.class);
        translationKey = getTrophy.getReturnType().getMethod("translationKey");
        getChar = glyph.getMethod("getChar", int.class);
        defaultIndex = glyph.getField("DEFAULT_CHAR_INDEX").getInt(null);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict)
            throws ReflectiveOperationException {
        if (trophyItem.isInstance(stack.func_77973_b())) {
            Object trophy = getTrophy.invoke(null, stack);
            if (trophy != null) {
                String key = (String) translationKey.invoke(trophy);
                return formattedKey(shown, stack.func_77973_b().func_77658_a() + ".entity.name", key, null,
                        primary, dict);
            }
        } else if (stack.func_77952_i() != defaultIndex) {
            Object glyph = getChar.invoke(null, stack.func_77952_i());
            return formatted(shown, "item.openblocks.glyph.with_char", glyph, glyph, primary, dict);
        }
        String key = stack.func_77973_b().func_77657_g(stack) + ".name";
        return checkedKey(shown, primary.apply(key), key, dict);
    }
}
