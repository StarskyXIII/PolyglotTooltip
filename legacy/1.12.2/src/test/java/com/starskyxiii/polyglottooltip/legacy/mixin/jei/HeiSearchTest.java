package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import static com.starskyxiii.polyglottooltip.legacy.integration.jei.JeiEnchantmentSearchTest.element;
import static com.starskyxiii.polyglottooltip.legacy.minecraft.EnchantmentNamesTest.silkTouch;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiFilterToken;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.JeiEnchantmentSearchTest;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiSecondaryIndex;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.JeiSearch;

import mezz.jei.gui.ingredients.IIngredientListElement;
import mezz.jei.search.ElementSearchLowMem;
import mezz.jei.search.GeneralizedSuffixTree;
import mezz.jei.search.PrefixInfo;
import mezz.jei.search.TokenInfo;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class HeiSearchTest {
    @BeforeClass
    public static void startIndex() {
        JeiEnchantmentSearchTest.startIndex();
    }

    @AfterClass
    public static void stopIndex() {
        JeiEnchantmentSearchTest.stopIndex();
    }

    @Test
    public void lowMemoryMixinStaticMethodsArePrivate() {
        for (Class<?> mixin : new Class<?>[] {HeiLowMemorySearchMixin.class, HeiSearchTokenMixin.class}) {
            for (Method method : mixin.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers())) {
                    assertTrue(method.toString(), Modifier.isPrivate(method.getModifiers()));
                }
            }
        }
    }

    @Test
    public void lowMemoryMatchesOnlyVisibleUnprefixedSecondaryNames() {
        ElementSearchLowMem search = new ElementSearchLowMem();
        IIngredientListElement<?> book = element(silkTouch(), "絲綢之觸", true);
        search.add(book);
        boolean nativeResult = search.getSearchResults(new TokenInfo("book", PrefixInfo.NO_PREFIX)).contains(book);
        assertFalse(nativeResult);
        Predicate<IIngredientListElement<?>> miss = element -> nativeResult;
        TokenInfo bookToken = HeiFilterToken.fromParsed(TokenInfo.parseRawToken("book"));
        assertTrue(HeiFilterToken.filter(bookToken, miss).test(book));
        TokenInfo silk = HeiFilterToken.fromParsed(TokenInfo.parseRawToken("silk touch"));
        assertTrue(HeiFilterToken.filter(silk, miss).test(book));
        IIngredientListElement<?> hidden = element(silkTouch(), "絲綢之觸", false);
        assertFalse(HeiFilterToken.filter(bookToken, miss).test(hidden));
        TokenInfo prefixed = new TokenInfo("book", PrefixInfo.get('@'));
        assertSame(miss, HeiFilterToken.filter(HeiFilterToken.fromParsed(prefixed), miss));
        assertTrue(HeiFilterToken.filter(bookToken, element -> true).test(hidden));
    }

    @Test
    public void registryLookupKeepsItsNativePredicateEvenWithTheSameText() {
        Predicate<IIngredientListElement<?>> miss = element -> false;
        TokenInfo lookup = new TokenInfo("book", PrefixInfo.NO_PREFIX);
        assertSame(miss, HeiFilterToken.filter(lookup, miss));
        assertSame(miss, HeiFilterToken.filter(HeiFilterToken.fromParsed(new TokenInfo("", PrefixInfo.NO_PREFIX)), miss));
    }

    @Test
    public void firstSearchCanFinishRefreshAfterModesChanged() throws ReflectiveOperationException {
        IIngredientListElement<?> book = element(silkTouch(), "絲綢之觸", true);
        AtomicReference<GeneralizedSuffixTree<Object>> visible = new AtomicReference<>();
        class Search extends ElementSearchLowMem implements HeiElementSearchAccessor {
            @Override
            public Map<?, ?> polyglot$searchables() {
                return Collections.singletonMap(PrefixInfo.NO_PREFIX, (HeiSecondaryIndex) visible::set);
            }
        }
        Search search = new Search();
        search.add(book);
        ItemStack stack = new ItemStack(new Item().func_77655_b("fixture.basicDrawer"));
        IIngredientListElement<?> drawer = element(stack, "基礎抽屜", true);
        search.add(drawer);
        HeiFilterMixin filter = new HeiFilterMixin() {
            @Override public void invalidateCache() {}
        };
        Field field = HeiFilterMixin.class.getDeclaredField("elementSearch");
        field.setAccessible(true);
        field.set(filter, search);
        filter.polyglot$searchChanged(null);
        GeneralizedSuffixTree<Object> empty = visible.get();
        filter.polyglot$rebuild();
        assertSame(empty, visible.get());
        assertFalse(filter.polyglot$needsIndex(""));
        assertTrue(filter.polyglot$needsIndex("book"));
        filter.polyglot$indexPending(JeiSearch.COMPLETE);
        for (String token : new String[] {"enchanted book", "book", "silk touch", "丝绸之触"}) {
            Set<Object> hits = new HashSet<>();
            visible.get().getSearchResults(token, hits);
            assertEquals(token, Collections.singleton(book), hits);
        }
        Set<Object> drawers = new HashSet<>();
        visible.get().getSearchResults("drawer", drawers);
        assertEquals(Collections.singleton(drawer), drawers);
        GeneralizedSuffixTree<Object> complete = visible.get();
        filter.polyglot$rebuild();
        assertFalse(filter.polyglot$needsIndex("book"));
        assertSame(complete, visible.get());
        field.set(filter, new Search());
        filter.polyglot$searchChanged(null);
        filter.polyglot$rebuild();
        assertTrue(filter.polyglot$needsIndex("book"));
    }
}
