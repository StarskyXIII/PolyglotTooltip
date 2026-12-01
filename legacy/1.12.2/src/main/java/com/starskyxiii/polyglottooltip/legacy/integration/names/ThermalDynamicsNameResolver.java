package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

final class ThermalDynamicsNameResolver implements SpecialItemNameResolver {
    private static final String PREFIX = "tile.thermaldynamics.duct.";
    private final IntegrationGuard guard;
    private final Class<?> itemBlockDuct;
    private final Class<?> itemDuct;
    private final Method id;
    private final Method valid;
    private final Method type;
    private final Field unlocalizedName;
    private final Field opaque;

    ThermalDynamicsNameResolver(IntegrationGuard guard) throws ReflectiveOperationException {
        this.guard = guard;
        ClassLoader loader = getClass().getClassLoader();
        itemBlockDuct = Class.forName("cofh.thermaldynamics.block.ItemBlockDuct", false, loader);
        itemDuct = Class.forName("cofh.thermaldynamics.duct.DuctItem", false, loader);
        Class<?> registry = Class.forName("cofh.thermaldynamics.duct.TDDucts", false, loader);
        id = itemBlockDuct.getMethod("id", ItemStack.class);
        valid = registry.getMethod("isValid", int.class);
        type = registry.getMethod("getType", int.class);
        unlocalizedName = type.getReturnType().getField("unlocalizedName");
        opaque = type.getReturnType().getField("opaque");
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return guard.active() && itemBlockDuct.isInstance(stack.func_77973_b());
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
                int ductId = (int) id.invoke(stack.func_77973_b(), stack);
                if (!(boolean) valid.invoke(null, ductId)) {
                    return null;
                }
                Object duct = type.invoke(null, ductId);
                NBTTagCompound tag = stack.func_77978_p();
                int density = itemDuct.isInstance(duct) && tag != null ? tag.func_74771_c("DenseType") : 0;
                return name((String) unlocalizedName.get(duct), opaque.getBoolean(duct), density, result.primary(),
                        NameParts.PRIMARY, dictionary);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Could not read Thermal Dynamics duct", error);
            }
        }, null);
    }

    static ResolvedName name(String duct, boolean opaque, int density, String shown, Function<String, String> primary,
                             SecondaryDictionary secondary) {
        String mode = density == 1 ? "dense" : density == 2 ? "vacuum" : null;
        List<String> missing = new ArrayList<>();
        String expected = render(duct, opaque, mode, primary, key -> true, key -> null, missing);
        String translated = NameParts.checked(shown, expected, () -> render(duct, opaque, mode, secondary::get,
                secondary::hasOwnKey, primary, missing));
        return ResolvedName.of(translated, missing);
    }

    private static String render(String duct, boolean opaque, String mode, Function<String, String> language,
                                 Predicate<String> hasTranslation, Function<String, String> fallback,
                                 List<String> missing) {
        String base = PREFIX + duct;
        if (opaque && language.apply(base + ".opaque.name") != null) {
            base += ".opaque";
            opaque = false;
        }
        if (mode != null && language.apply(base + "." + mode + ".name") != null) {
            base += "." + mode;
            mode = null;
        }

        String key = base + ".name";
        String name = language.apply(key);
        if (name == null) {
            name = fallback.apply(key);
        }
        name = NameParts.format(name);
        if (name == null) {
            return null;
        }
        if (!hasTranslation.test(key)) {
            missing.add(name);
        }
        if (opaque) {
            name = wrap("opaque", name, language, hasTranslation, fallback, missing);
        }
        return mode == null || name == null ? name : wrap(mode, name, language, hasTranslation, fallback, missing);
    }

    private static String wrap(String modifier, String name, Function<String, String> language,
                               Predicate<String> hasTranslation, Function<String, String> fallback, List<String> missing) {
        String key = PREFIX + modifier + ".name";
        String format = language.apply(key);
        if (format == null) {
            format = fallback.apply(key);
        }
        if (format != null && !hasTranslation.test(key)) {
            for (String literal : format.split("%(?:1\\$)?s")) {
                if (literal.codePoints().anyMatch(Character::isLetter)) {
                    missing.add(literal.trim());
                }
            }
        }
        return NameParts.format(format, name);
    }
}
