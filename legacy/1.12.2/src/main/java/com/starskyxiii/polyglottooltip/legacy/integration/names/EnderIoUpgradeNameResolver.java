package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

final class EnderIoUpgradeNameResolver extends NamesIntegration.CheckedResolver {
    EnderIoUpgradeNameResolver(IntegrationGuard guard) throws ClassNotFoundException {
        this(guard, Class.forName("crazypants.enderio.base.material.upgrades.ItemUpgrades", false,
                NamesIntegration.class.getClassLoader()));
    }

    EnderIoUpgradeNameResolver(IntegrationGuard guard, Class<?> itemType) {
        super(guard, itemType::isInstance);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict) {
        Item item = stack.func_77973_b();
        String base = item.func_77658_a();
        String key = item.func_77657_g(stack) + ".name";
        String child = primary.apply(key);
        if (base.equals(item.func_77667_c(stack))) {
            return checkedKey(shown, child, key, dict);
        }
        String template = base + ".with";
        String expected = NameParts.format(primary.apply(template), child);
        if (child == null || expected == null || !NameParts.normalize(expected).equals(shown)) {
            return null;
        }
        String format = dict.get(template);
        List<String> missing = new ArrayList<>();
        String translated = NameParts.orPrimary(child, translation(key, dict), text -> null, missing);
        if (format == null) {
            format = primary.apply(template);
        }
        if (!dict.hasOwnKey(template)) {
            for (String literal : format.split("%(?:1\\$)?s")) {
                if (literal.codePoints().anyMatch(Character::isLetter)) {
                    missing.add(NameParts.normalize(literal));
                }
            }
        }
        return ResolvedName.of(NameParts.format(format, translated), missing);
    }
}
