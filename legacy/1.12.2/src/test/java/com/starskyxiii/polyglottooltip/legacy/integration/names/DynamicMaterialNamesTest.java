package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

public class DynamicMaterialNamesTest {
    private static final String MODEL = "deepmoblearning.data_model.display_name";
    private static final String OLD = "item.deepmoblearning.data_model_blaze.name";
    private static final String MATERIAL = "material.Dilithium.name";
    private static final String DUST = "type.dust.name";
    private static final String ORE = "type.ore.name";

    private static Map<String, String> entries(String... pairs) {
        Map<String, String> values = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put(pairs[i], pairs[i + 1]);
        }
        return values;
    }

    private static SecondaryDictionary chinese(Map<String, String> english, String... pairs) {
        Map<String, String> translated = entries(pairs);
        return SecondaryDictionary.load("zh_tw", (language, sink) ->
                ("zh_tw".equals(language) ? translated : english).forEach(sink));
    }

    @Test
    public void oreProductChecksPrimaryOverrideAndPrefersSecondaryOverride() {
        String override = "item.Dilithium.dust.name";
        Map<String, String> primary = entries(override, "Crystal Powder", MATERIAL, "Dilithium", DUST, "Dust");
        SecondaryDictionary target = chinese(primary, override, "結晶粉", MATERIAL, "雙鋰", DUST, "粉");
        assertEquals("結晶粉", LibVulpesNameResolver.name("item", "Dilithium", "dust", "Crystal Powder",
                primary::get, target).name());
        assertNull(LibVulpesNameResolver.name("item", "Dilithium", "dust", "Dilithium Dust", primary::get, target));
        assertNull(LibVulpesNameResolver.name("item", "Dilithium", "dust", "Custom Dust", primary::get, target));
    }

    @Test
    public void oreProductComposesPartsAndReportsEnglishFallback() {
        Map<String, String> primary = entries(MATERIAL, "Dilithium", DUST, "Dust");
        ResolvedName both = LibVulpesNameResolver.name("item", "Dilithium", "dust", "Dilithium Dust", primary::get,
                chinese(primary, MATERIAL, "雙鋰", DUST, "粉"));
        assertEquals("雙鋰 粉", both.name());
        assertFalse(both.partial());
        ResolvedName partial = LibVulpesNameResolver.name("item", "Dilithium", "dust", "Dilithium Dust", primary::get,
                chinese(primary, MATERIAL, "雙鋰"));
        assertEquals("雙鋰 Dust", partial.name());
        assertEquals(Collections.singletonList("Dust"), partial.untranslated());
    }

    public static class OreProduct {
        public String name() {
            return "ORE";
        }
    }

    @Test
    public void oreBlockUsesMaterialMetadataAndLowerCaseProductForTileOverride() throws ReflectiveOperationException {
        OreProduct ore = new OreProduct();
        Map<String, String> primary = entries(MATERIAL, "Dilithium", ORE, "Ore");
        assertEquals("晶礦", LibVulpesNameResolver.oreName("material.Dilithium", ore, "Dilithium Ore", primary::get,
                chinese(primary, "tile.Dilithium.ore.name", "晶礦")).name());
        assertEquals("雙鋰 礦", LibVulpesNameResolver.oreName("material.Dilithium", ore, "Dilithium Ore", primary::get,
                chinese(primary, MATERIAL, "雙鋰", ORE, "礦")).name());
        assertNull(LibVulpesNameResolver.oreName("material.Dilithium", ore, "Pack Ore", primary::get, chinese(primary)));
    }

    @Test
    public void modelPrefersLegacyTranslationAndKeepsTheVisibleTier() {
        SecondaryDictionary dict = chinese(entries(), OLD, "§b烈焰使者數據模型§r", MODEL, "%s模型");
        ResolvedName name = DeepMobEvolutionNameResolver.name("Blaze Data Model (Basic)", OLD, MODEL,
                "%s Data Model", "Blaze", "Basic", dict, () -> { throw new AssertionError(); }, text -> null);
        assertEquals("烈焰使者數據模型 (Basic)", name.name());
        assertEquals(Collections.singletonList("Basic"), name.untranslated());
        assertEquals("烈焰使者數據模型", DeepMobEvolutionNameResolver.name("Blaze Data Model", OLD, MODEL,
                "%s Data Model", "Blaze", null, dict, () -> null, text -> null).name());
    }

    @Test
    public void modelUsesMatchingAssociatedEntityAndReverseLookupForTheTier() {
        SecondaryDictionary dict = chinese(entries(), MODEL, "%1$s模型", "entity.Blaze.name", "烈焰使者",
                "tier.basic", "基礎");
        Function<String, String> english = entries("entity.Blaze.name", "Blaze")::get;
        ResolvedName name = DeepMobEvolutionNameResolver.name("Blaze 数据模型 (Basic)", OLD, MODEL,
                "%s 数据模型", "Blaze", "Basic", dict,
                () -> DeepMobEvolutionNameResolver.entityTranslation("Blaze", "Blaze", dict, english, key -> "烈焰人"),
                text -> "Basic".equals(text) ? "tier.basic" : null);
        assertEquals("烈焰使者模型 (基礎)", name.name());
        assertFalse(name.partial());
        assertNull(DeepMobEvolutionNameResolver.entityTranslation("Blaze", "Pack Monster", dict, english, key -> null));
    }

    @Test
    public void livingMatterUsesReverseLookupAndPristineMatterReportsMissingFragments() {
        String living = "deepmoblearning.living_matter.display_name";
        SecondaryDictionary dict = chinese(entries(), living, "%s物質", "dimension.label", "主世界");
        ResolvedName translated = DeepMobEvolutionNameResolver.name("Overworldian Matter", null, living,
                "%s Matter", "Overworldian", null, dict, () -> null, text -> "dimension.label");
        assertEquals("主世界物質", translated.name());
        String pristine = "deepmoblearning.pristine_matter.display_name";
        ResolvedName partial = DeepMobEvolutionNameResolver.name("Pristine Alien Matter", null, pristine,
                "Pristine %s Matter", "Alien", null, chinese(entries(pristine, "Pristine %s Matter")),
                () -> null, text -> null);
        assertEquals("Pristine Alien Matter", partial.name());
        assertEquals(Arrays.asList("Alien", "Pristine", "Matter"), partial.untranslated());
    }

    @Test
    public void modelRejectsRenamedBaseAndSpoofedTierEvenWithLegacyTranslation() {
        SecondaryDictionary dict = chinese(entries(), OLD, "模型");
        for (String actual : Arrays.asList("Pack Model (Basic)", "Blaze Data Model (Other)", "Blaze Data Model")) {
            assertNull(DeepMobEvolutionNameResolver.name(actual, OLD, MODEL, "%s Data Model", "Blaze",
                    "Basic", dict, () -> null, text -> null));
        }
    }
}
