package com.starskyxiii.polyglottooltip.integration.apothicenchanting;
//~ minecraft_116_packages minecraft_legacy_components minecraft_118_factories

import com.starskyxiii.polyglottooltip.integration.ReflectionHelper;
import com.starskyxiii.polyglottooltip.minecraft.ComponentFactory;
import com.starskyxiii.polyglottooltip.LanguageCache;
import com.starskyxiii.polyglottooltip.SecondaryTooltipUtil;
import com.starskyxiii.polyglottooltip.search.ChineseScriptSearchMatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >1.20.1 {
import net.minecraft.core.Holder;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.enchantment.Enchantment;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ApothicEnchantmentLibraryUtil {

    private ApothicEnchantmentLibraryUtil() {
    }

    public static boolean matchesSearch(String query, Component enchantmentName) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isEmpty() || enchantmentName == null) {
            return true;
        }

        List<String> candidates = new ArrayList<>();
        candidates.add(enchantmentName.getString());
        candidates.addAll(LanguageCache.getInstance().resolveComponentsForAll(enchantmentName));
        return ChineseScriptSearchMatcher.containsMatch(normalizedQuery, candidates);
    }

    public static List<FormattedText> insertSecondaryNameLines(List<FormattedText> original,
                                                               Component enchantmentName,
                                                               int wrapWidth) {
        if (original == null || original.isEmpty() || enchantmentName == null) {
            return original;
        }

        List<Component> secondaryLines = SecondaryTooltipUtil.getSecondaryNameLines(enchantmentName);
        if (secondaryLines.isEmpty()) {
            return original;
        }

        Font font = Minecraft.getInstance() == null ? null : Minecraft.getInstance().font;
        List<FormattedText> updated = new ArrayList<>(original.size() + secondaryLines.size());
        updated.add(original.get(0));

        for (Component secondary : secondaryLines) {
            if (font != null && wrapWidth > 0) {
                updated.addAll(font.getSplitter().splitLines(secondary, wrapWidth, secondary.getStyle()));
            } else {
                updated.add(secondary);
            }
        }

        updated.addAll(original.subList(1, original.size()));
        return updated;
    }

    public static Optional<Component> getHoveredEnchantmentName(Object screen, int mouseX, int mouseY) {
        if (screen == null) {
            return Optional.empty();
        }

        return invokeHoveredSlot(screen, mouseX, mouseY)
                .flatMap(ApothicEnchantmentLibraryUtil::getEnchantmentName);
    }

    public static Optional<Component> getEnchantmentName(Object slot) {
        if (slot == null) {
            return Optional.empty();
        }

        //? if >1.20.1 {
        return invokeSlotEnchantment(slot)
                .filter(Holder.class::isInstance)
                .map(Holder.class::cast)
                .map(Holder::value)
                .filter(Enchantment.class::isInstance)
                .map(Enchantment.class::cast)
                .map(Enchantment::description);
        //?} else {
        /*return invokeSlotEnchantment(slot)
                .filter(Enchantment.class::isInstance)
                .map(Enchantment.class::cast)
                .map(ApothicEnchantmentLibraryUtil::getEnchantmentDisplayName);
        *///?}
    }

    private static Optional<Object> invokeHoveredSlot(Object screen, int mouseX, int mouseY) {
        return ReflectionHelper.findPublicMethod(screen.getClass(), "getHoveredSlot", int.class, int.class)
                .flatMap(method -> ReflectionHelper.invoke(method, screen, mouseX, mouseY));
    }

    private static Optional<Object> invokeSlotEnchantment(Object slot) {
        Optional<Method> method = ReflectionHelper.findDeclaredMethod(slot.getClass(), "ench");
        if (method.isPresent()) {
            return ReflectionHelper.invoke(method.get(), slot);
        }
        return ReflectionHelper.readDeclaredField(slot, "ench");
    }

    public static Component getEnchantmentDisplayName(Enchantment enchantment) {
        //? if <=1.20.1 {
        /*return ComponentFactory.translatable(enchantment.getDescriptionId());
        *///?} else {
        return enchantment.description();
        //?}
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
