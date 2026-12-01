package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.Settings;

import net.minecraft.block.Block;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

public final class FluidSecondaryNames {
    @FunctionalInterface
    public interface Resolver {
        Function<SecondaryDictionary, String> match(FluidStack stack, String actual);
    }

    private static final List<Resolver> RESOLVERS = new CopyOnWriteArrayList<>();

    private FluidSecondaryNames() {}

    public static void register(Resolver resolver) {
        RESOLVERS.add(resolver);
    }

    public static Map<String, String> of(FluidStack stack) {
        return of(stack, SecondaryLanguages.dictionaries());
    }

    public static String forDictionary(FluidStack stack, SecondaryDictionary dictionary) {
        String language = dictionary.languageCode();
        return of(stack, Collections.singletonMap(language, dictionary.withoutFallback())).get(language);
    }

    static SecondaryNames forContainer(FluidStack stack, String primary, Settings settings) {
        Map<String, SecondaryDictionary> dictionaries = new LinkedHashMap<>();
        SecondaryLanguages.dictionaries().forEach((code, dictionary) ->
                dictionaries.put(code, dictionary.withoutFallback()));
        return SecondaryNames.of(primary, settings.displayLanguages(), of(stack, dictionaries),
                settings.alwaysShow(), SecondaryLanguages.currentLanguage());
    }

    @SuppressWarnings("deprecation")
    private static Map<String, String> of(FluidStack stack, Map<String, SecondaryDictionary> dictionaries) {
        Fluid fluid = stack == null ? null : stack.getFluid();
        if (fluid == null) {
            return Collections.emptyMap();
        }
        try {
            String actual = TextFormatting.func_110646_a(fluid.getLocalizedName(stack)).trim();
            Block block = fluid.getBlock();
            String key = consistentKey(actual, Arrays.asList(fluid.getUnlocalizedName(stack),
                    block == null ? null : block.func_149739_a() + ".name"),
                    candidate -> TextFormatting.func_110646_a(I18n.func_74838_a(candidate)).trim());
            return resolve(stack, key, actual, dictionaries, RESOLVERS);
        } catch (RuntimeException error) {
            FailureLog.debug("fluid|" + FailureLog.failureKey(fluid, error),
                    "Fluid consistency check failed for " + fluid.getClass().getName(), error);
            return Collections.emptyMap();
        }
    }

    static Map<String, String> resolve(FluidStack stack, String key, String actual,
                                       Map<String, SecondaryDictionary> dictionaries, List<Resolver> resolvers) {
        Map<String, String> standard = resolve(key, actual, actual, dictionaries);
        if (!standard.isEmpty() || dictionaries.isEmpty()) {
            return standard;
        }
        for (Resolver resolver : resolvers) {
            Function<SecondaryDictionary, String> matched = resolver.match(stack, actual);
            if (matched != null) {
                Map<String, String> names = translate(matched, dictionaries);
                if (!names.isEmpty()) {
                    return names;
                }
            }
        }
        return standard;
    }

    public static SecondaryNames names(FluidStack stack) {
        Map<String, String> names = of(stack);
        return names.isEmpty() ? SecondaryNames.EMPTY : displayed(stack.getLocalizedName(), names);
    }

    public static SecondaryNames displayed(String primary, Map<String, String> namesByLanguage) {
        Settings settings = Config.settings();
        return SecondaryNames.of(primary, settings.displayLanguages(), namesByLanguage, settings.alwaysShow(),
                SecondaryLanguages.currentLanguage());
    }

    static String consistentKey(String actual, List<String> candidates, Function<String, String> translate) {
        for (String candidate : candidates) {
            if (candidate != null && actual != null && actual.equals(translate.apply(candidate))) {
                return candidate;
            }
        }
        return null;
    }

    public static Map<String, String> resolve(String key, String actual, String expected,
                                              Map<String, SecondaryDictionary> dictionaries) {
        if (key == null || actual == null || !actual.equals(expected)) {
            return Collections.emptyMap();
        }
        return translate(dictionary -> dictionary.get(key), dictionaries);
    }

    private static Map<String, String> translate(Function<SecondaryDictionary, String> matched,
                                                  Map<String, SecondaryDictionary> dictionaries) {
        Map<String, String> names = new LinkedHashMap<>();
        for (Map.Entry<String, SecondaryDictionary> entry : dictionaries.entrySet()) {
            String name = matched.apply(entry.getValue());
            if (name != null) {
                names.put(entry.getKey(), name);
            }
        }
        return Collections.unmodifiableMap(names);
    }
}
