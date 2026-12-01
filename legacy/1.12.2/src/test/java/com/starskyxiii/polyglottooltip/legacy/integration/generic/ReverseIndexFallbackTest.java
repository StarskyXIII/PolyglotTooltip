package com.starskyxiii.polyglottooltip.legacy.integration.generic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import java.util.function.Function;

import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

public class ReverseIndexFallbackTest {
    private final SecondaryDictionary primary = SecondaryDictionary.load("zh_tw", (language, sink) -> {
        if (!"zh_tw".equals(language)) {
            return;
        }
        sink.accept("backpack.white.name", "§f白色");
        sink.accept("item.fireworksCharge.white", "白色");
        sink.accept("backpack.iron.name", "鐵");
        sink.accept("material.iron.name", "鐵");
        sink.accept("item.actuallyadditions.item_misc_knife_blade.name", "刀刃");
        sink.accept("item.tconstruct.knife_blade.name", "刀刃");
        sink.accept("element.light.name", "光");
        sink.accept("gui.appliedenergistics2.LightTunnel", "光");
        sink.accept("backpack.blue.name", "藍色");
        sink.accept("gui.appliedenergistics2.Blue", "藍色");
        sink.accept("item.industrialforegoing_laser_lens.name", "雷射聚焦透鏡");
    });
    private final SecondaryDictionary english = SecondaryDictionary.load("en_us", (language, sink) -> {
        sink.accept("item.fireworksCharge.white", "White");
        sink.accept("material.iron.name", "Iron");
        sink.accept("item.tconstruct.knife_blade.name", "Knife Blade");
        sink.accept("gui.appliedenergistics2.LightTunnel", "Light");
        sink.accept("gui.appliedenergistics2.Blue", "Blue");
        sink.accept("item.industrialforegoing_laser_lens.name", "Laser Lens");
    });
    private final ReverseIndex index = ReverseIndex.of(primary);
    private final Function<String, String> translate = text -> index.translate(text, english);

    @Test
    public void singleAndAmbiguousValuesResolveAgainstTheTargetDictionary() {
        assertEquals(5, index.ambiguous());
        assertEquals("Laser Lens", translate.apply("雷射聚焦透鏡"));
        assertEquals("backpack.white.name", index.keyOf("白色"));
        assertEquals("White", translate.apply(" 白色 "));
        assertEquals("Iron", translate.apply("鐵"));
        assertEquals("Knife Blade", translate.apply("刀刃"));
        assertEquals("Light", translate.apply("光"));
    }

    @Test
    public void candidatesPreferNameKeysThenLexicalOrderAndSkipEmptyTranslations() {
        SecondaryDictionary source = SecondaryDictionary.load("zh_tw", (language, sink) -> {
            sink.accept("z.name", "光");
            sink.accept("a", "光");
            sink.accept("b.name", "光");
        });
        ReverseIndex ordered = ReverseIndex.of(source);
        SecondaryDictionary all = SecondaryDictionary.load("en_us", (language, sink) -> {
            sink.accept("a", "Plain");
            sink.accept("b.name", "First name");
            sink.accept("z.name", "Last name");
        });
        assertEquals("b.name", ordered.keyOf("光"));
        assertEquals("First name", ordered.translate("光", all));

        SecondaryDictionary partial = SecondaryDictionary.load("en_us", (language, sink) -> {
            sink.accept("b.name", "");
            sink.accept("z.name", "Last name");
            sink.accept("a", "Plain");
        });
        assertEquals("Last name", ordered.translate("光", partial));
        SecondaryDictionary last = SecondaryDictionary.load("en_us", (language, sink) -> sink.accept("a", "Plain"));
        assertEquals("Plain", ordered.translate("光", last));
        SecondaryDictionary empty = SecondaryDictionary.load("en_us", (language, sink) -> sink.accept("a", ""));
        assertNull(ordered.translate("光", empty));
    }

    @Test
    public void prefersTheItemNamespaceForAmbiguousUpgradeNames() {
        SecondaryDictionary source = SecondaryDictionary.load("zh_tw", (language, sink) -> {
            sink.accept("button.de.tierUp.txt", "升級");
            sink.accept("info.thermalexpansion.augment.0", "升級");
        });
        SecondaryDictionary target = SecondaryDictionary.load("en_us", (language, sink) -> {
            sink.accept("button.de.tierUp.txt", "Tier Up");
            sink.accept("info.thermalexpansion.augment.0", "Augment");
        });
        ReverseIndex upgrades = ReverseIndex.of(source);
        assertEquals("Augment", upgrades.translate("升級", target, "thermalexpansion"));
        assertEquals("Tier Up", upgrades.translate("升級", target, "draconicevolution"));
        assertEquals("Tier Up", upgrades.translate("升級", target, "minecraft"));
        assertEquals("Tier Up", upgrades.translate("升級", target));
    }

    @Test
    public void matchesWholeNamespaceSegmentsAndSkipsBlankMatches() {
        SecondaryDictionary source = SecondaryDictionary.load("zh_tw", (language, sink) -> {
            sink.accept("a.name", "零件");
            sink.accept("item.aether.part", "零件");
            sink.accept("item:AE_blank", "零件");
            sink.accept("item:AE_part", "零件");
        });
        SecondaryDictionary target = SecondaryDictionary.load("en_us", (language, sink) -> {
            sink.accept("a.name", "Default");
            sink.accept("item.aether.part", "Other mod");
            sink.accept("item:AE_blank", "  ");
            sink.accept("item:AE_part", "AE part");
        });
        ReverseIndex parts = ReverseIndex.of(source);
        assertEquals("AE part", parts.translate("零件", target, "ae"));
        assertEquals("Default", parts.translate("零件", target, "ether"));
    }

    @Test
    public void skyFactoryNamesTranslateEveryFormatArgumentAndCompositePart() {
        assertComplete("White Laser Lens", CompositeNameResolver.compose("雷射聚焦透鏡", "白色 雷射聚焦透鏡",
                english.get("item.industrialforegoing_laser_lens.name"), translate));
        assertComplete("Knife Blade Pattern", FormatNameResolver.compose("%s模具", "刀刃模具", "%s Pattern", translate));
        assertComplete("ME Glass Cable - Blue", CompositeNameResolver.compose("ME玻璃線纜", "ME玻璃線纜 - 藍色",
                "ME Glass Cable", translate));
        assertComplete("P2P Tunnel - Light", CompositeNameResolver.compose("P2P通道", "P2P通道 - 光",
                "P2P Tunnel", translate));
    }

    private static void assertComplete(String expected, ResolvedName resolved) {
        assertEquals(expected, resolved.name());
        assertFalse(resolved.partial());
    }
}
