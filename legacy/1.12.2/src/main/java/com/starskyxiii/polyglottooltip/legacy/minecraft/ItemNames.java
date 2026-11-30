package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.starskyxiii.polyglottooltip.legacy.Config;

import net.minecraft.item.ItemStack;

public final class ItemNames {
    public static final String STANDARD_SOURCE = "standard";

    private static final NameCache<Views> CACHE = new NameCache<>();

    private ItemNames() {}

    public static SecondaryNames of(ItemStack stack) {
        return views(stack).display(Config.settings().alwaysShow());
    }

    public static SecondaryNames forSearch(ItemStack stack) {
        return views(stack).search;
    }

    private static Views views(ItemStack stack) {
        if (stack == null || stack.func_190926_b()) {
            return Views.EMPTY;
        }
        SecondaryLanguages.Snapshot snapshot = SecondaryLanguages.snapshot();
        Map<String, SecondaryDictionary> dictionaries = snapshot.dictionaries;
        if (dictionaries.isEmpty()) {
            return Views.EMPTY;
        }
        boolean renamed = stack.func_82837_s();
        boolean enchanted = EnchantmentNames.hasEnchantments(stack);
        if (renamed && !enchanted) {
            return Views.EMPTY;
        }
        String language = SecondaryLanguages.currentLanguage();
        int nbtHash = stack.func_77942_o() ? stack.func_77978_p().hashCode() : 0;
        NameCache.Key key = new NameCache.Key(
                stack.func_77973_b(), stack.func_77960_j(), nbtHash, snapshot.generation, language);
        Views cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Views display = renamed ? Views.EMPTY : resolveDisplay(stack, dictionaries, language);
        Views resolved = enchanted ? new Views(display, EnchantmentNames.forSearch(stack, dictionaries)) : display;
        CACHE.put(key, resolved);
        return resolved;
    }

    private static Views resolveDisplay(ItemStack stack, Map<String, SecondaryDictionary> dictionaries, String language) {
        ConsistencyCheck.Result result = ConsistencyCheck.resolve(stack, dictionaries);
        Map<String, String> names = result.names();
        Map<String, List<String>> untranslated = null;
        String source = STANDARD_SOURCE;
        if (result.handOff()) {
            SpecialItemNameResolvers.Resolution resolution = SpecialItemNameResolvers.resolution(stack, result, dictionaries);
            names = resolution.names();
            untranslated = resolution.untranslated();
            source = resolution.resolver() == null ? null : resolution.resolver().getClass().getSimpleName();
        }
        return new Views(result.primary(), new ArrayList<>(dictionaries.keySet()), names, untranslated,
                language, source);
    }

    static final class Views {
        private static final Views EMPTY = new Views();
        private final SecondaryNames all;
        private final SecondaryNames distinct;
        private final SecondaryNames search;

        private Views() {
            all = distinct = search = SecondaryNames.EMPTY;
        }

        private Views(Views display, List<String> enchantments) {
            all = display.all;
            distinct = display.distinct;
            search = all.withAdditionalNames(enchantments);
        }

        Views(String primary, List<String> languages, Map<String, String> names, Map<String, List<String>> untranslated,
              String currentLanguage, String source) {
            all = SecondaryNames.of(primary, languages, names, untranslated, true, currentLanguage).withSource(source);
            search = all;
            distinct = names.containsKey(currentLanguage)
                    ? SecondaryNames.of(primary, languages, names, untranslated, false, currentLanguage).withSource(source)
                    : all;
        }

        SecondaryNames display(boolean alwaysShow) {
            return alwaysShow ? all : distinct;
        }
    }
}
