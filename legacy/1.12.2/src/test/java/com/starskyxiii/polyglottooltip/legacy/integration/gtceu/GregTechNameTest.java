package com.starskyxiii.polyglottooltip.legacy.integration.gtceu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import net.minecraft.util.text.TextComponentTranslation;

public class GregTechNameTest {
    private static final String IRON = "gregtech.material.iron";
    private static final String PAPER = "gregtech.material.paper";
    private static final String PREFIX = "item.material.oreprefix.";

    private final Map<String, String> en = new HashMap<>();
    private final Map<String, String> zh = new HashMap<>();

    public GregTechNameTest() {
        en.put(IRON, "Iron");
        zh.put(IRON, "铁");
    }

    private void prefix(String prefix, String enTemplate, String zhTemplate, String shown, String expected) {
        en.put(PREFIX + prefix, enTemplate);
        zh.put(PREFIX + prefix, zhTemplate);
        GregTechName name = GregTechName.prefix(IRON, prefix, false);
        assertTrue(shown, name.matches(shown, en::get));
        assertEquals(expected, name.translate(zh::get));
    }

    @Test
    public void ordinaryIngotsAndDusts() {
        prefix("ingot", "%s Ingot", "%s锭", "Iron Ingot", "铁锭");
        prefix("dust", "%s Dust", "%s粉", "Iron Dust", "铁粉");
    }

    @Test
    public void stoneTypeSelectsTheOrePrefix() {
        prefix("oreNetherrack", "Nether %s Ore", "地狱%s矿石", "Nether Iron Ore", "地狱铁矿石");
        prefix("oreBlackgranite", "Granite %s Ore", "黑花岗岩%s矿石", "Granite Iron Ore", "黑花岗岩铁矿石");
    }

    @Test
    public void compressedBlocksAndFrames() {
        prefix("block", "Block of %s", "%s块", "Block of Iron", "铁块");
        prefix("frameGt", "%s Frame Box", "%s框架", "Iron Frame Box", "铁框架");
    }

    @Test
    public void wiresCablesAndBothPipeTypes() {
        prefix("wireGtSingle", "1x %s Wire", "1x%s导线", "1x Iron Wire", "1x铁导线");
        prefix("cableGtSingle", "1x %s Cable", "1x%s线缆", "1x Iron Cable", "1x铁线缆");
        prefix("pipeTinyFluid", "Tiny %s Fluid Pipe", "微型%s流体管道", "Tiny Iron Fluid Pipe", "微型铁流体管道");
        prefix("pipeSmallItem", "Small %s Item Pipe", "小型%s物品管道", "Small Iron Item Pipe", "小型铁物品管道");
    }

    @Test
    public void directMaterialOverrideTakesPrecedenceInEachDictionary() {
        zh.put(PREFIX + "dust", "%s粉");
        zh.put(PREFIX + "polymer.dust", "%s纸浆");
        zh.put("item." + PAPER + ".dust", "纸屑");
        en.put("item." + PAPER + ".dust", "Chad");
        GregTechName dust = GregTechName.prefix(PAPER, "dust", true);
        assertTrue(dust.matches("Chad", en::get));
        assertEquals("纸屑", dust.translate(zh::get));
    }

    @Test
    public void polymerRequiresBothThePropertyAndTheSpecialTemplate() {
        String rubber = "gregtech.material.rubber";
        en.put(rubber, "Rubber");
        zh.put(rubber, "橡胶");
        en.put(PREFIX + "plate", "%s Plate");
        en.put(PREFIX + "polymer.plate", "%s Sheet");
        zh.put(PREFIX + "plate", "%s板");
        GregTechName sheet = GregTechName.prefix(rubber, "plate", true);
        assertTrue(sheet.matches("Rubber Sheet", en::get));
        assertEquals("橡胶板", sheet.translate(zh::get));
        assertTrue(GregTechName.prefix(rubber, "plate", false).matches("Rubber Plate", en::get));
    }

    @Test
    public void unknownPrefixFallsBackToMaterial() {
        GregTechName name = GregTechName.prefix(IRON, "custom", false);
        assertEquals("Iron", name.translate(en::get));
        zh.put(PREFIX + "custom", PREFIX + "custom");
        assertEquals("铁", name.translate(zh::get));
    }

    @Test
    public void toolUsesItsFullTemplateKeyAndTheStackMaterial() {
        String template = "item.gt.tool.pickaxe.name";
        en.put(template, "%s Pickaxe");
        zh.put(template, "%1$s镐");
        GregTechName tool = GregTechName.tool(template, IRON);
        assertTrue(tool.matches("Iron Pickaxe", en::get));
        assertEquals("铁镐", tool.translate(zh::get));
        assertFalse(tool.matches("Custom Pickaxe", en::get));
        zh.remove(IRON);
        assertNull(tool.translate(zh::get));
    }

    private GregTechName fluid(String state, String material) {
        TextComponentTranslation component = new TextComponentTranslation("gregtech.fluid." + state,
                new TextComponentTranslation(material));
        return language -> GregTechName.fluid(component, language);
    }

    @Test
    public void fluidStatesRetainTheirOwnTemplates() {
        String[][] states = {
                {"generic", "%s", "%s", "Iron", "铁"},
                {"liquid_generic", "Liquid %s", "液态%s", "Liquid Iron", "液态铁"},
                {"gas_generic", "%s Gas", "气态%s", "Iron Gas", "气态铁"},
                {"gas_vapor", "%s Vapor", "%s蒸汽", "Iron Vapor", "铁蒸汽"},
                {"plasma", "%s Plasma", "%s等离子体", "Iron Plasma", "铁等离子体"}
        };
        for (String[] state : states) {
            en.put("gregtech.fluid." + state[0], state[1]);
            zh.put("gregtech.fluid." + state[0], state[2]);
            GregTechName name = fluid(state[0], IRON);
            assertTrue(state[0], name.matches(state[3], en::get));
            assertEquals(state[0], state[4], name.translate(zh::get));
        }
    }

    @Test
    public void fluidLeafOverrideCanBePresentInOnlyOneLanguage() {
        TextComponentTranslation leaf = new TextComponentTranslation(IRON);
        zh.put("fluid." + IRON, "铁水");
        assertEquals("铁水", GregTechName.fluid(leaf, zh::get));
        TextComponentTranslation override = new TextComponentTranslation("fluid." + IRON);
        assertEquals("Iron", GregTechName.fluid(override, en::get));
    }

    @Test
    public void overridesThatDisagreeWithTheDisplayedItemOrFluidDoNotMatch() {
        en.put(PREFIX + "ingot", "%s Ingot");
        assertFalse(GregTechName.prefix(IRON, "ingot", false).matches("Pack Alloy", en::get));
        en.put("gregtech.fluid.generic", "%s");
        assertFalse(fluid("generic", IRON).matches("Pack Coolant", en::get));
    }
}
