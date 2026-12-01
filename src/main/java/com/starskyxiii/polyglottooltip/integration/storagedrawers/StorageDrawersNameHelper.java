package com.starskyxiii.polyglottooltip.integration.storagedrawers;
//~ minecraft_116_packages minecraft_legacy_components minecraft_118_factories

import com.starskyxiii.polyglottooltip.integration.ReflectionHelper;
import com.starskyxiii.polyglottooltip.minecraft.ComponentFactory;
import com.starskyxiii.polyglottooltip.LanguageCache;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.Optional;
import java.util.function.Function;

public final class StorageDrawersNameHelper {

    private static final String ITEM_DRAWERS = "com.jaquadro.minecraft.storagedrawers.item.ItemDrawers";
    private static final String ITEM_TRIM = "com.jaquadro.minecraft.storagedrawers.item.ItemTrim";
    private static final String BLOCK_STANDARD_DRAWERS = "com.jaquadro.minecraft.storagedrawers.block.BlockStandardDrawers";
    private static final String BLOCK_TRIM = "com.jaquadro.minecraft.storagedrawers.block.BlockTrim";

    private StorageDrawersNameHelper() {
    }

    public static Optional<String> tryResolveSpecialName(ItemStack stack,
                                                         Function<Component, Optional<String>> componentResolver) {
        //? if <=1.19.2 {
        /*if (stack == null || stack.isEmpty()
                || !isSupportedBlock(Block.byItem(stack.getItem()))) {
            return Optional.empty();
        }
        Optional<String> currentName = componentResolver.apply(
                ComponentFactory.translatable(stack.getItem().getDescriptionId()));
        String primaryName = stack.getItem().getName(stack).getString();
        Optional<String> englishName = LanguageCache.getInstance().resolveEnglishComponent(
                ComponentFactory.translatable(stack.getItem().getDescriptionId()));
        Optional<String> legacyName = tryCreateSpecialName(stack).flatMap(componentResolver);
        return preferTranslatedName(currentName, primaryName, englishName, legacyName);
        *///?} else {
        return tryCreateSpecialName(stack).flatMap(componentResolver);
        //?}
    }

    public static Optional<Component> tryCreateSpecialName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }

        Item item = stack.getItem();
        //? if >1.19.2 {
        if (!isSupportedItem(item)) {
            return Optional.empty();
        }
        //?}

        Block block = Block.byItem(item);
        if (block == null || !isSupportedBlock(block)) {
            return Optional.empty();
        }

        //? if <=1.19.2 {
        /*return createLegacyName(item.getDescriptionId());
        *///?} else {

        Optional<String> matKey = ReflectionHelper.invokeMethod(block, "getMatKey", String.class);
        Optional<String> matNameKey = ReflectionHelper.invokeMethod(block, "getNameMatKey", String.class);
        Optional<String> typeNameKey = ReflectionHelper.invokeMethod(block, "getNameTypeKey", String.class);
        if (matKey.isEmpty() || matKey.get() == null || matKey.get().isBlank() || matNameKey.isEmpty() || typeNameKey.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(ComponentFactory.translatable(typeNameKey.get(), ComponentFactory.translatable(matNameKey.get())));
        //?}
    }

    static Optional<String> preferTranslatedName(Optional<String> currentName,
                                                  String primaryName,
                                                  Optional<String> englishName,
                                                  Optional<String> legacyName) {
        if (currentName.isPresent()
                && englishName.map(english -> !currentName.get().equals(english))
                .orElseGet(() -> !currentName.get().equals(primaryName))) {
            return currentName;
        }
        return legacyName.isPresent() ? legacyName : currentName;
    }

    //? if <=1.19.2 {
    /*private static Optional<Component> createLegacyName(String descriptionId) {
        String prefix = "block.storagedrawers.";
        if (descriptionId == null || !descriptionId.startsWith(prefix)) {
            return Optional.empty();
        }

        String path = descriptionId.substring(prefix.length());
        if (path.endsWith("_trim")) {
            String material = path.substring(0, path.length() - "_trim".length());
            if ("dark_oak".equals(material)) {
                material = "big_oak";
            }
            return Optional.of(ComponentFactory.translatable("tile.storagedrawers.trim." + material + ".name"));
        }

        String layout = drawerLayout(path);
        if (layout == null) {
            return Optional.empty();
        }
        return Optional.of(ComponentFactory.translatable(
                "tile.storagedrawers.basicDrawers." + layout + ".name"));
    }

    private static String drawerLayout(String path) {
        if (path.endsWith("_full_drawers_1")) return "fulldrawers1";
        if (path.endsWith("_full_drawers_2")) return "fulldrawers2";
        if (path.endsWith("_full_drawers_4")) return "fulldrawers4";
        if (path.endsWith("_half_drawers_2")) return "halfdrawers2";
        if (path.endsWith("_half_drawers_4")) return "halfdrawers4";
        return null;
    }
    *///?}

    private static boolean isSupportedItem(Item item) {
        return isClassOrSuperclass(item, ITEM_DRAWERS) || isClassOrSuperclass(item, ITEM_TRIM);
    }

    private static boolean isSupportedBlock(Block block) {
        return isClassOrSuperclass(block, BLOCK_STANDARD_DRAWERS) || isClassOrSuperclass(block, BLOCK_TRIM);
    }

    private static boolean isClassOrSuperclass(Object target, String className) {
        Class<?> current = target.getClass();
        while (current != null) {
            if (className.equals(current.getName())) {
                return true;
            }
            current = current.getSuperclass();
        }
        return false;
    }
}
