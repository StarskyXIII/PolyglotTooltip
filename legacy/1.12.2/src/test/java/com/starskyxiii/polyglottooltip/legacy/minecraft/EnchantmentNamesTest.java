package com.starskyxiii.polyglottooltip.legacy.minecraft;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.StorageSearchText;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.SearchTokens;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public class EnchantmentNamesTest {
    @BeforeClass
    public static void loadTranslations() {
        Bootstrap.func_151354_b();
        SecondaryLanguages.reloadAsync(Arrays.asList("en_us", "zh_tw"), () -> (code, sink) -> {
            boolean english = code.equals("en_us");
            sink.accept("item.fixture.basicDrawer.name", english ? "Basic Drawer" : "基礎抽屜");
            sink.accept("item.enchantedBook.name", english ? "Enchanted Book" : "附魔書");
            sink.accept("enchantment.untouching", english ? "Silk Touch" : "絲綢之觸");
            sink.accept("enchantment.damage.all", english ? "Sharpness" : "鋒利");
            sink.accept("enchantment.level.4", "IV");
        }, Runnable::run, Runnable::run, () -> {});
    }

    public static EnchantmentData silkTouch() {
        return new EnchantmentData(Enchantment.func_180305_b("silk_touch"), 1);
    }

    @Test
    public void onlyListTagsPassTheEnchantmentCheck() {
        ItemStack stack = new ItemStack(Items.field_151045_i);
        assertFalse(EnchantmentNames.hasEnchantments(stack));
        NBTTagCompound tag = new NBTTagCompound();
        stack.func_77982_d(tag);
        tag.func_74778_a("StoredEnchantments", "invalid");
        assertFalse(EnchantmentNames.hasEnchantments(stack));
        tag.func_74782_a("StoredEnchantments", new NBTTagList());
        assertTrue(EnchantmentNames.hasEnchantments(stack));
        tag.func_82580_o("StoredEnchantments");
        tag.func_74782_a("ench", new NBTTagList());
        assertTrue(EnchantmentNames.hasEnchantments(stack));
    }

    @Test
    public void bookTitleAndSearchKeepDistinctCachedViews() {
        ItemStack book = ItemEnchantedBook.func_92111_a(silkTouch());
        ItemEnchantedBook.func_92115_a(book, new EnchantmentData(Enchantment.func_180305_b("sharpness"), 4));
        List<String> title = ItemNames.of(book).names();
        assertEquals(Collections.singletonList("附魔書"), title);
        SecondaryNames search = ItemNames.forSearch(book);
        assertSame(search, ItemNames.forSearch(book.func_77946_l()));
        assertTrue(search.names().containsAll(Arrays.asList("Silk Touch", "Sharpness IV", "絲綢之觸", "鋒利 IV")));
        assertFalse(search.names().contains("Silk Touch I"));
        List<String> tokens = SearchTokens.of("Book", search.names(), true, text -> text.toLowerCase(Locale.ROOT));
        String terminal = StorageSearchText.compose("Book", search.names(), true);
        for (String term : Arrays.asList("silk touch", "丝绸之触", "絲綢之觸", "sharpness iv")) {
            assertTrue(term, tokens.contains(term));
            assertTrue(term, terminal.contains(term));
        }
        assertSame(title, ItemNames.of(book).names());
    }

    @Test
    public void renamedBooksAndEquipmentRetainEnchantmentsOnlyForSearch() {
        ItemStack tool = new ItemStack(Items.field_151046_w);
        tool.func_77966_a(silkTouch().field_76302_b, 1);
        for (ItemStack stack : Arrays.asList(tool, ItemEnchantedBook.func_92111_a(silkTouch()))) {
            stack.func_151001_c("Keepsake");
            assertTrue(ItemNames.of(stack).isEmpty());
            SecondaryNames search = ItemNames.forSearch(stack);
            assertTrue(search.names().contains("Silk Touch"));
            assertSame(search, ItemNames.forSearch(stack));
        }
    }
}
