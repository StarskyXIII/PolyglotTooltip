package com.starskyxiii.polyglottooltip.legacy.minecraft;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

public class TooltipLinesTest {
    private static final TooltipLines LINES = new TooltipLines(stack -> SecondaryNames.of("鐵錠",
            Collections.singletonList("en_us"), Collections.singletonMap("en_us", "Iron Ingot"), false, "zh_tw"));

    @Test
    public void alwaysShowChangesOutputFromTheSameCachedNames() {
        int generation = SecondaryLanguages.generation();
        ItemNames.Views cached = new ItemNames.Views("Stone", Collections.singletonList("en_us"),
                Collections.singletonMap("en_us", "Rock"), null, "en_us", "standard");
        List<String> lines = new ArrayList<>(Collections.singletonList("Stone"));
        TooltipLines.insertAfterName(lines, cached.display(false).names(), "&7");
        assertEquals(Collections.singletonList("Stone"), lines);
        TooltipLines.insertAfterName(lines, cached.display(true).names(), "&7");
        assertEquals(Arrays.asList("Stone", "&7Rock"), lines);
        List<String> renamed = new ArrayList<>(Collections.singletonList("Rock"));
        TooltipLines.insertAfterName(renamed, cached.display(true).names(), "&7");
        assertEquals(Collections.singletonList("Rock"), renamed);
        assertEquals(generation, SecondaryLanguages.generation());
    }

    private static List<String> tooltip() {
        List<String> lines = new ArrayList<>(Arrays.asList("鐵錠", "Minecraft"));
        LINES.onTooltip(new ItemTooltipEvent(null, null, lines, ITooltipFlag.TooltipFlags.NORMAL));
        return lines;
    }

    @Test
    public void insertsSecondaryNamesAfterTheNameLine() {
        List<String> lines = tooltip();
        assertEquals(3, lines.size());
        assertTrue(lines.get(1).endsWith("Iron Ingot"));
    }

    @Test
    public void addsNothingWhileSecondaryLinesAreSkipped() {
        List<String> lines = TooltipLines.withoutSecondaryLines(TooltipLinesTest::tooltip);
        assertEquals(Arrays.asList("鐵錠", "Minecraft"), lines);
        assertFalse(TooltipLines.skipped());
        assertEquals(3, tooltip().size());
    }

    @Test
    public void nestedSkipsRestoreTheOuterState() {
        TooltipLines.withoutSecondaryLines(() -> {
            TooltipLines.withoutSecondaryLines(() -> null);
            assertTrue(TooltipLines.skipped());
            return null;
        });
        assertFalse(TooltipLines.skipped());
    }

    @Test
    public void clearsTheSkipWhenTheActionThrows() {
        try {
            TooltipLines.withoutSecondaryLines(() -> {
                throw new IllegalStateException("tooltip failed");
            });
            fail();
        } catch (IllegalStateException expected) {
            assertEquals("tooltip failed", expected.getMessage());
        }
        assertFalse(TooltipLines.skipped());
        assertEquals(3, tooltip().size());
    }

    @Test
    public void skipsOnlyTheCallingThread() throws InterruptedException {
        List<List<String>> other = new ArrayList<>();
        TooltipLines.withoutSecondaryLines(() -> {
            Thread thread = new Thread(() -> other.add(tooltip()));
            thread.start();
            try {
                thread.join();
            } catch (InterruptedException error) {
                throw new IllegalStateException(error);
            }
            return null;
        });
        assertEquals(3, other.get(0).size());
    }

    @Test
    public void insertsNamesAfterTheFirstLineWithThePrefix() {
        List<String> lines = new ArrayList<>(Arrays.asList("水", "1000 mB"));
        TooltipLines.insertAfterName(lines, Arrays.asList("Water", "みず"), "§7");
        assertEquals(Arrays.asList("水", "§7Water", "§7みず", "1000 mB"), lines);
    }

    @Test
    public void pairsEachTitleWithFluidNamesInItsOwnLanguage() {
        List<String> languages = Arrays.asList("en_us", "ja_jp", "fr_fr");
        Map<String, String> translations = new HashMap<>();
        translations.put("en_us", "Quantum Tank V");
        translations.put("ja_jp", "量子タンク V");
        translations.put("fr_fr", "Réservoir V");
        SecondaryNames titles = SecondaryNames.of("量子缸 V", languages, translations, false, "zh_cn");
        translations.clear();
        translations.put("en_us", "Oxygen Gas");
        translations.put("ja_jp", "酸素ガス");
        SecondaryNames fluid = SecondaryNames.of("气态氧", languages, translations, false, "zh_cn");
        assertEquals(Arrays.asList("Quantum Tank V (Oxygen Gas)", "量子タンク V (酸素ガス)", "Réservoir V"),
                ContainedFluidNames.combine("量子缸 V", titles, Collections.singletonList(fluid), languages));

        translations.clear();
        translations.put("en_us", "Tank");
        translations.put("ja_jp", "Tank");
        titles = SecondaryNames.of("储罐", languages, translations, false, "zh_cn");
        assertEquals(Collections.singletonList("Tank"), titles.names());
        assertEquals(Arrays.asList("Tank (Oxygen Gas)", "Tank (酸素ガス)"),
                ContainedFluidNames.combine("储罐", titles, Collections.singletonList(fluid), languages));
    }

    @Test
    public void skipsNamesEqualToTheShownName() {
        List<String> lines = new ArrayList<>(Arrays.asList("§bHydrogen", "1000 mB"));
        TooltipLines.insertAfterName(lines, Arrays.asList("Hydrogen", "水素"), "§7");
        assertEquals(Arrays.asList("§bHydrogen", "§7水素", "1000 mB"), lines);
    }

    @Test
    public void insertsAtTheTopOfAnEmptyTooltip() {
        List<String> lines = new ArrayList<>();
        TooltipLines.insertAfterName(lines, Collections.singletonList("Water"), "");
        assertEquals(Collections.singletonList("Water"), lines);
    }
}
