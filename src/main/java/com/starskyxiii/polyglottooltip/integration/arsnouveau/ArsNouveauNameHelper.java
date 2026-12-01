package com.starskyxiii.polyglottooltip.integration.arsnouveau;
//~ minecraft_identifier minecraft_legacy_components minecraft_116_packages minecraft_118_factories

import com.starskyxiii.polyglottooltip.integration.ReflectionHelper;
import com.starskyxiii.polyglottooltip.minecraft.ComponentFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Function;

public final class ArsNouveauNameHelper {

    private static final String PERK_ITEM = "com.hollingsworth.arsnouveau.common.items.PerkItem";
    private static final String RITUAL_TABLET = "com.hollingsworth.arsnouveau.common.items.RitualTablet";
    private static final String FAMILIAR_SCRIPT = "com.hollingsworth.arsnouveau.common.items.FamiliarScript";
    private static final String GLYPH = "com.hollingsworth.arsnouveau.common.items.Glyph";

    private ArsNouveauNameHelper() {
    }

    public static Optional<String> tryResolveSpecialName(ItemStack stack, Function<Component, Optional<String>> resolver) {
        return tryCreateSpecialName(stack).flatMap(resolver);
    }

    public static Optional<Component> tryCreateSpecialName(ItemStack stack) {
        return tryCreateSpecialName(stack.getItem());
    }

    public static Optional<Component> tryCreateSpecialName(Item item) {
        String className = item.getClass().getName();
        if (PERK_ITEM.equals(className)) {
            return ReflectionHelper.readField(item, "perk").flatMap(ArsNouveauNameHelper::createThreadName);
        }
        if (RITUAL_TABLET.equals(className)) {
            return ReflectionHelper.readField(item, "ritual").flatMap(ArsNouveauNameHelper::createRitualTabletName);
        }
        if (FAMILIAR_SCRIPT.equals(className)) {
            return ReflectionHelper.readField(item, "familiar").flatMap(ArsNouveauNameHelper::createBoundScriptName);
        }
        if (GLYPH.equals(className)) {
            return ReflectionHelper.readField(item, "spellPart").flatMap(ArsNouveauNameHelper::createGlyphName);
        }
        return Optional.empty();
    }

    private static Optional<Component> createThreadName(Object perk) {
        return ReflectionHelper.invokeMethod(perk, "getPerkName", Component.class)
                .map(perkName -> ComponentFactory.translatable("ars_nouveau.thread_of", perkName));
    }

    private static Optional<Component> createRitualTabletName(Object ritual) {
        return ReflectionHelper.invokeMethod(ritual, "getRegistryName", ResourceLocation.class)
                .map(id -> ComponentFactory.translatable("ars_nouveau.tablet_of", itemNameComponent(id)));
    }

    private static Optional<Component> createBoundScriptName(Object familiar) {
        return ReflectionHelper.invokeMethod(familiar, "getLangName", Component.class)
                .map(familiarName -> ComponentFactory.translatable("ars_nouveau.bound_script", familiarName));
    }

    private static Optional<Component> createGlyphName(Object spellPart) {
        return ReflectionHelper.invokeMethod(spellPart, "getLocalizationKey", String.class)
                .map(ComponentFactory::translatable)
                .map(spellName -> ComponentFactory.translatable("ars_nouveau.glyph_of", spellName));
    }

    private static Component itemNameComponent(ResourceLocation id) {
        return ComponentFactory.translatable("item." + id.getNamespace() + "." + id.getPath());
    }
}
