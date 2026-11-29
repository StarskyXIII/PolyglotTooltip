package com.starskyxiii.polyglottooltip.legacy.integration.gtceu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.generic.FormatNameResolver;
import com.starskyxiii.polyglottooltip.legacy.integration.generic.ReverseIndex;

import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;

@FunctionalInterface
interface GregTechName {
    @SuppressWarnings("deprecation")
    Function<String, String> PRIMARY = key -> I18n.func_94522_b(key) ? I18n.func_74838_a(key) : null;

    String translate(Function<String, String> language);

    default boolean matches(String actual, Function<String, String> primary) {
        String expected = translate(primary);
        return expected != null && actual != null && actual.equals(ReverseIndex.normalize(expected));
    }

    static GregTechName prefix(String material, String prefix, boolean polymer) {
        return language -> {
            String direct = language.apply("item." + material + "." + prefix);
            if (direct != null) {
                return direct;
            }
            String base = "item.material.oreprefix.";
            String key = base + "polymer." + prefix;
            String template = polymer ? language.apply(key) : null;
            if (template == null) {
                key = base + prefix;
                template = language.apply(key);
            }
            String part = language.apply(material);
            String formatted = format(template, part);
            return template == null || key.equals(formatted) ? part : formatted;
        };
    }

    static GregTechName tool(String templateKey, String material) {
        return language -> format(language.apply(templateKey), language.apply(material));
    }

    static String format(String template, String part) {
        return template == null ? null : FormatNameResolver.render(template, Collections.singletonList(part));
    }

    static String fluid(TextComponentTranslation component, Function<String, String> language) {
        String key = component.func_150268_i();
        Object[] args = component.func_150271_j();
        if (args.length == 0) {
            String material = key.startsWith("fluid.") ? key.substring("fluid.".length()) : key;
            String override = language.apply("fluid." + material);
            return override == null ? language.apply(material) : override;
        }
        String template = language.apply(key);
        if (template == null) {
            return null;
        }
        List<String> parts = new ArrayList<>(args.length);
        for (Object arg : args) {
            if (!(arg instanceof TextComponentTranslation)) {
                return null;
            }
            parts.add(fluid((TextComponentTranslation) arg, language));
        }
        return FormatNameResolver.render(template, parts);
    }
}
