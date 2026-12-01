package com.starskyxiii.polyglottooltip.legacy.integration.generic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;

import com.google.common.collect.ImmutableListMultimap;
import com.starskyxiii.polyglottooltip.legacy.PolyglotTooltipMod;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryLanguages;

import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

public final class ReverseIndex {
    private static final Pattern STYLE = Pattern.compile("(?i)§[0-9a-fk-or]");
    private static final Comparator<String> KEY_ORDER = Comparator
            .comparing((String key) -> !key.endsWith(".name"))
            .thenComparing(Comparator.naturalOrder());
    private static ReverseIndex current;

    private final int generation;
    private final Map<String, String> keys;
    private final ImmutableListMultimap<String, String> alternatives;
    private final int ambiguous;

    ReverseIndex(Iterable<String> keys, Function<String, String> values) {
        this(-1, keys, values);
    }

    private ReverseIndex(int generation, Iterable<String> keys, Function<String, String> values) {
        List<String> ordered = new ArrayList<>();
        keys.forEach(ordered::add);
        ordered.sort(KEY_ORDER);
        Map<String, String> index = new HashMap<>();
        ImmutableListMultimap.Builder<String, String> alternatives = ImmutableListMultimap.builder();
        int duplicates = 0;
        String previousKey = null;
        for (String key : ordered) {
            String value = normalize(values.apply(key));
            if (value.isEmpty() || value.indexOf('%') >= 0 || !hasLetter(value)) {
                continue;
            }
            if (index.putIfAbsent(value, key) != null) {
                duplicates++;
                if (!key.equals(previousKey)) {
                    alternatives.put(value, key);
                }
            }
            previousKey = key;
        }
        this.generation = generation;
        this.keys = Collections.unmodifiableMap(index);
        this.alternatives = alternatives.build();
        this.ambiguous = duplicates;
    }

    public static ReverseIndex of(SecondaryDictionary dictionary) {
        return new ReverseIndex(dictionary.keys(), dictionary::get);
    }

    public static synchronized ReverseIndex current() {
        int generation = SecondaryLanguages.generation();
        if (current == null || current.generation != generation) {
            SecondaryDictionary primary = primaryDictionary();
            current = new ReverseIndex(generation, primary.keys(), primary::get);
            if (current.ambiguous > 0) {
                LogManager.getLogger(PolyglotTooltipMod.MOD_ID).debug(
                        "{} reverse index has {} duplicate values; trying keys in priority order",
                        primary.languageCode(), current.ambiguous);
            }
        }
        return current;
    }

    public static synchronized void invalidate() {
        current = null;
    }

    private static SecondaryDictionary primaryDictionary() {
        String language = SecondaryLanguages.currentLanguage();
        SecondaryDictionary loaded = SecondaryLanguages.dictionaries().get(language);
        return loaded != null ? loaded
                : SecondaryDictionary.load(Minecraft.func_71410_x().func_110442_L(), language);
    }

    public static String normalize(String text) {
        return text == null ? "" : STYLE.matcher(text).replaceAll("").trim();
    }

    private static boolean hasLetter(String text) {
        return text.codePoints().anyMatch(Character::isLetter);
    }

    public String keyOf(String primaryText) {
        return keys.get(normalize(primaryText));
    }

    public String translate(String primaryText, SecondaryDictionary dictionary) {
        return translate(primaryText, dictionary, null);
    }

    static String itemNamespace(ItemStack stack) {
        Item item = stack == null ? null : stack.func_77973_b();
        ResourceLocation id = item == null ? null : item.getRegistryName();
        return id == null ? null : id.func_110624_b();
    }

    public String translate(String primaryText, SecondaryDictionary dictionary, String preferredNamespace) {
        String value = normalize(primaryText);
        String key = keys.get(value);
        if (key == null) {
            return null;
        }
        boolean prefer = preferredNamespace != null && !preferredNamespace.isEmpty();
        // Keep the first usable translation in KEY_ORDER while looking for one owned by the item.
        String fallback = translation(dictionary, key, prefer);
        List<String> otherKeys = alternatives.get(value);
        if (otherKeys.isEmpty() || (fallback != null && (!prefer || matchesNamespace(key, preferredNamespace)))) {
            return fallback;
        }
        for (String alternative : otherKeys) {
            String candidate = translation(dictionary, alternative, prefer);
            if (candidate != null) {
                if (!prefer || matchesNamespace(alternative, preferredNamespace)) {
                    return candidate;
                }
                if (fallback == null) {
                    fallback = candidate;
                }
            }
        }
        return fallback;
    }

    private static String translation(SecondaryDictionary dictionary, String key, boolean skipBlank) {
        String text = dictionary.get(key);
        if (text == null || text.isEmpty() || (skipBlank && text.trim().isEmpty())) {
            return null;
        }
        return text;
    }

    private static boolean matchesNamespace(String key, String namespace) {
        int length = namespace.length();
        for (int start = 0; start + length <= key.length(); start++) {
            int end = start + length;
            if ((start == 0 || isSeparator(key.charAt(start - 1)))
                    && (end == key.length() || isSeparator(key.charAt(end)))
                    && key.regionMatches(true, start, namespace, 0, length)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSeparator(char c) {
        return c == '.' || c == ':' || c == '_';
    }

    public int ambiguous() {
        return ambiguous;
    }
}
