package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;

import net.minecraft.item.ItemStack;

final class Ae2VariantNameResolver implements SpecialItemNameResolver {
    private static final String LUMEN = "gui.appliedenergistics2.Lumen";
    private final IntegrationGuard guard;
    private final Class<?> part;
    private final Class<?> paint;
    private final Method typeByStack;
    private final Method variantOf;
    private final Method isCable;
    private final Method extraName;
    private final Method extraKey;
    private final Method paintColor;
    private final Field colorKey;
    private final Object[] colors;

    Ae2VariantNameResolver(IntegrationGuard guard, Class<?> part, Class<?> paint) throws ReflectiveOperationException {
        this.guard = guard;
        this.part = part;
        this.paint = paint;
        typeByStack = part.getMethod("getTypeByStack", ItemStack.class);
        variantOf = part.getMethod("variantOf", int.class);
        Class<?> type = typeByStack.getReturnType();
        isCable = type.getMethod("isCable");
        extraName = type.getDeclaredMethod("getExtraName");
        extraName.setAccessible(true);
        extraKey = extraName.getReturnType().getMethod("getUnlocalized");
        paintColor = paint.getMethod("getColor", ItemStack.class);
        Class<?> color = paintColor.getReturnType();
        colorKey = color.getField("unlocalizedName");
        colors = color.getEnumConstants();
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return guard.active() && (part.isInstance(stack.func_77973_b()) || paint.isInstance(stack.func_77973_b()));
    }

    @Override
    public String resolve(ItemStack stack, ConsistencyCheck.Result result, String languageCode,
                          SecondaryDictionary dictionary) {
        ResolvedName name = resolveName(stack, result, languageCode, dictionary);
        return name == null ? null : name.name();
    }

    @Override
    public ResolvedName resolveName(ItemStack stack, ConsistencyCheck.Result result, String languageCode,
                                    SecondaryDictionary dictionary) {
        if (result.key() == null) {
            return null;
        }
        return guard.call(() -> {
            try {
                return name(stack.func_77973_b(), stack, stack.func_77952_i(), result.key(), result.primary(),
                        NameParts.PRIMARY, dictionary::get, NameParts.reverse(dictionary));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Could not read AE2 item variant", error);
            }
        }, null);
    }

    ResolvedName name(Object item, ItemStack stack, int damage, String base, String shown,
                      Function<String, String> primary, Function<String, String> secondary,
                      Function<String, String> reverse) throws ReflectiveOperationException {
        String suffix;
        boolean lumen = false;
        if (paint.isInstance(item)) {
            suffix = (String) colorKey.get(paintColor.invoke(item, stack));
            lumen = damage >= 20;
        } else {
            Object type = typeByStack.invoke(item, stack);
            if ((boolean) isCable.invoke(type)) {
                int variant = (int) variantOf.invoke(item, damage);
                if (variant < 0 || variant >= colors.length) {
                    return null;
                }
                suffix = (String) colorKey.get(colors[variant]);
            } else {
                Object extra = extraName.invoke(type);
                if (extra == null) {
                    return null;
                }
                suffix = (String) extraKey.invoke(extra);
            }
        }
        NameParts.Joined name = new NameParts.Joined(reverse)
                .part(primary.apply(base), ResolvedName.of(secondary.apply(base))).text(Ae2FacadeNameResolver.SEPARATOR);
        if (lumen) {
            name.part(primary.apply(LUMEN), ResolvedName.of(secondary.apply(LUMEN))).text(" ");
        }
        return name.part(primary.apply(suffix), ResolvedName.of(secondary.apply(suffix))).checked(shown);
    }
}
