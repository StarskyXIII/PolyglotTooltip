package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class EnchantmentNames {
    private EnchantmentNames() {}

    static boolean hasEnchantments(ItemStack stack) {
        NBTTagCompound tag = stack.func_77978_p();
        return tag != null && (tag.func_150297_b("StoredEnchantments", 9) || tag.func_150297_b("ench", 9));
    }

    public static Map<String, String> secondaryNames(Enchantment enchantment, int level,
                                                     Map<String, SecondaryDictionary> dictionaries) {
        return translations(enchantment.func_77320_a(), "enchantment.level." + level,
                level != 1 || enchantment.func_77325_b() != 1, null, dictionaries);
    }

    static Map<String, String> translations(String key, String levelKey, boolean withLevel, String suffix,
                                             Map<String, SecondaryDictionary> dictionaries) {
        Map<String, String> names = new LinkedHashMap<>();
        dictionaries.forEach((language, dictionary) -> {
            String name = dictionary.get(key);
            if (name != null) {
                String translated = suffix == null
                        ? compose(name, withLevel ? dictionary.get(levelKey) : null, withLevel)
                        : name + suffix;
                if (translated != null) {
                    names.put(language, translated);
                }
            }
        });
        return names;
    }

    static String compose(String name, String levelText, boolean withLevel) {
        if (name == null || withLevel && levelText == null) {
            return null;
        }
        return withLevel ? name + " " + levelText : name;
    }

    static List<String> forSearch(ItemStack stack, Map<String, SecondaryDictionary> dictionaries) {
        List<String> names = new ArrayList<>();
        EnchantmentHelper.func_82781_a(stack).forEach((enchantment, level) -> {
            try {
                names.add(enchantment.func_77316_c(level));
                names.addAll(secondaryNames(enchantment, level, dictionaries).values());
            } catch (RuntimeException error) {
                FailureLog.debug("enchantment|" + FailureLog.failureKey(enchantment, error),
                        "Could not index names for enchantment " + enchantment.getClass().getName(), error);
            }
        });
        return names;
    }
}
