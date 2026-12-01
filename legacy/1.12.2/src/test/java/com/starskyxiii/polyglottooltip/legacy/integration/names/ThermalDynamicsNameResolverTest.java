package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

public class ThermalDynamicsNameResolverTest {
    private final Map<String, String> zh = new HashMap<>();
    private final Map<String, String> en = new HashMap<>();

    private void entry(String suffix, String chinese, String english) {
        String key = "tile.thermaldynamics.duct." + suffix + ".name";
        if (chinese != null) {
            zh.put(key, chinese);
        }
        if (english != null) {
            en.put(key, english);
        }
    }

    @Before
    public void languages() {
        entry("itemFast", "動能物品管道", "Impulse Itemduct");
        entry("opaque", "不透明%s", "%s (Opaque)");
        entry("vacuum", "真空%s", "Vacuum %s");
        entry("dense", "緻密%s", "Dense %s");
        entry("structure.opaque", "結構管道", "Structuralduct");
    }

    private ResolvedName name(String duct, boolean opaque, int mode, String shown) {
        SecondaryDictionary dictionary = SecondaryDictionary.load("en_us", (language, sink) -> en.forEach(sink));
        return ThermalDynamicsNameResolver.name(duct, opaque, mode, shown, zh::get, dictionary);
    }

    @Test
    public void composesBothModifiersInLanguageOrder() {
        assertEquals("Vacuum Impulse Itemduct (Opaque)", name("itemFast", true, 2, "真空不透明動能物品管道").name());
        assertEquals("Dense Impulse Itemduct", name("itemFast", false, 1, "緻密動能物品管道").name());
        assertEquals("Impulse Itemduct", name("itemFast", false, 0, "動能物品管道").name());
        assertNull(name("itemFast", true, 2, "私人管道"));
    }

    @Test
    public void looksUpOverridesIndependentlyAndKeepsPendingOuterFormats() {
        assertEquals("Structuralduct", name("structure", true, 0, "結構管道").name());
        entry("itemFast.dense", null, "Dense Override");
        assertEquals("Dense Override (Opaque)", name("itemFast", true, 1, "緻密不透明動能物品管道").name());
        entry("itemFast.opaque", "密閉管", null);
        entry("itemFast.opaque.vacuum", "特製管", null);
        assertEquals("Vacuum Impulse Itemduct (Opaque)", name("itemFast", true, 2, "特製管").name());
    }

    @Test
    public void reportsMissingBaseAndFormatWithoutExposingPlaceholders() {
        en.remove("tile.thermaldynamics.duct.itemFast.name");
        en.remove("tile.thermaldynamics.duct.vacuum.name");
        ResolvedName partial = name("itemFast", true, 2, "真空不透明動能物品管道");
        assertEquals("真空動能物品管道 (Opaque)", partial.name());
        assertEquals(Arrays.asList("動能物品管道", "真空"), partial.untranslated());
    }
}
