package com.starskyxiii.polyglottooltip.legacy.integration.jei;

import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.EnchantmentNamesTest;

import mezz.jei.gui.ingredients.IIngredientListElement;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.item.ItemEnchantedBook;

public class JeiEnchantmentSearchTest {
    @BeforeClass
    public static void startIndex() {
        EnchantmentNamesTest.loadTranslations();
        JeiSearch.attach(new IntegrationGuard("jei"));
    }

    @AfterClass
    public static void stopIndex() {
        JeiSearch.attach(null);
    }

    public static IIngredientListElement<?> element(Object ingredient, String displayName, boolean visible) {
        return (IIngredientListElement<?>) Proxy.newProxyInstance(JeiEnchantmentSearchTest.class.getClassLoader(),
                new Class<?>[] {IIngredientListElement.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getIngredient": return ingredient;
                        case "getDisplayName": return displayName;
                        case "isVisible": return visible;
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        default: throw new AssertionError(method);
                    }
                });
    }

    @Test
    public void bothIngredientRepresentationsIndexEnchantmentNames() {
        EnchantmentData data = EnchantmentNamesTest.silkTouch();
        for (Object ingredient : Arrays.asList(data, ItemEnchantedBook.func_92111_a(data))) {
            Set<String> tokens = new HashSet<>();
            JeiSearch.indexPositions(Collections.singletonList(element(ingredient, "附魔書", true)), 0,
                    JeiSearch.COMPLETE, (token, position) -> tokens.add(token));
            assertTrue(tokens.toString(), tokens.containsAll(Arrays.asList("silk touch", "絲綢之觸", "丝绸之触")));
            if (ingredient == data) {
                assertTrue(tokens.contains("enchanted book"));
            }
        }
    }
}
