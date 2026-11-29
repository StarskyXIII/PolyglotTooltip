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
        return views(stack).all;
    }

    private static Views views(ItemStack stack) {
        if (stack == null || stack.func_190926_b() || stack.func_82837_s()) {
            return Views.EMPTY;
        }
        SecondaryLanguages.Snapshot snapshot = SecondaryLanguages.snapshot();
        Map<String, SecondaryDictionary> dictionaries = snapshot.dictionaries;
        if (dictionaries.isEmpty()) {
            return Views.EMPTY;
        }
        int nbtHash = stack.func_77942_o() ? stack.func_77978_p().hashCode() : 0;
        NameCache.Key key = new NameCache.Key(
                stack.func_77973_b(), stack.func_77960_j(), nbtHash, snapshot.generation);
        Views cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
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
        Views resolved = new Views(result.primary(), new ArrayList<>(dictionaries.keySet()), names, untranslated,
                SecondaryLanguages.currentLanguage(), source);
        CACHE.put(key, resolved);
        return resolved;
    }

    static final class Views {
        private static final Views EMPTY = new Views();
        private final SecondaryNames all;
        private final SecondaryNames distinct;

        private Views() {
            all = distinct = SecondaryNames.EMPTY;
        }

        Views(String primary, List<String> languages, Map<String, String> names, Map<String, List<String>> untranslated,
              String currentLanguage, String source) {
            all = SecondaryNames.of(primary, languages, names, untranslated, true, currentLanguage).withSource(source);
            String shown = primary == null ? null : SecondaryNames.plain(primary);
            boolean hasHidden = names.containsKey(currentLanguage)
                    || all.names().stream().map(SecondaryNames::plain).anyMatch(name -> name.equals(shown));
            distinct = hasHidden ? SecondaryNames.of(primary, languages, names, untranslated, false, currentLanguage)
                    .withSource(source) : all;
        }

        SecondaryNames display(boolean alwaysShow) {
            return alwaysShow ? all : distinct;
        }
    }
}
