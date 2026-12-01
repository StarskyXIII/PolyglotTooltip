package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.text.translation.LanguageMap;

public class TinkersBoltCoreTest {
    public static class Part extends Item implements TinkersArmorAndPatternTest.ToolPart {
        @Override public String func_77658_a() { return "item.test_bolt_part"; }
        @Override public String func_77667_c(ItemStack stack) { return func_77658_a(); }
        @Override public String func_77653_i(ItemStack stack) { return "鐵部件"; }
    }
    public static class Bolt extends Part {
        @Override public String func_77658_a() { return "item.test_bolt_core"; }
        @Override public String func_77653_i(ItemStack stack) {
            return stack.func_77978_p().func_74779_i("shown");
        }
    }
    public static class Material {
        final String id;
        Material(String id) { this.id = id; }
        public String getIdentifier() { return id; }
    }
    public static class Tags {
        public static Material getMaterialFromStack(ItemStack stack) { return new Material("test_iron"); }
        public static NBTTagList getBaseMaterialsTagList(ItemStack stack) {
            return stack.func_77978_p().func_150295_c("slots", 8);
        }
        public static List<Material> getMaterialsFromTagList(NBTTagList slots) {
            List<Material> materials = new ArrayList<>();
            for (int i = 0; i < slots.func_74745_c(); i++) {
                materials.add(new Material(slots.func_150307_f(i)));
            }
            return materials;
        }
    }

    private static TinkersNameResolver resolver;
    private static SecondaryDictionary dictionary;

    @BeforeClass
    public static void setup() throws Exception {
        Bootstrap.func_151354_b();
        LanguageMap.inject(new ByteArrayInputStream(("item.test_bolt_core.name=弩箭核心\n"
                + "item.test_bolt_part.test_iron=鐵部件\nmaterial.test_iron.name=鐵\n"
                + "material.test_naga.name=娜迦鱗片\n").getBytes(StandardCharsets.UTF_8)));
        dictionary = SecondaryDictionary.load("en_us", (lang, sink) -> {
            sink.accept("item.test_bolt_core.name", "Bolt Core");
            sink.accept("material.test_iron.name", "Iron");
            sink.accept("material.test_naga.name", "Naga Scale");
            sink.accept("item.test_bolt_part.test_iron", "Iron Part");
        });
        resolver = new TinkersNameResolver(new IntegrationGuard("test"), new ClassLoader() {
            @Override public Class<?> loadClass(String name) throws ClassNotFoundException {
                switch (name) {
                    case "slimeknights.tconstruct.tools.ranged.item.BoltCore": return Bolt.class;
                    case "slimeknights.tconstruct.library.tools.IToolPart": return TinkersArmorAndPatternTest.ToolPart.class;
                    case "slimeknights.tconstruct.library.tools.Pattern": return TinkersArmorAndPatternTest.Pattern.class;
                    case "slimeknights.tconstruct.library.tools.ToolCore": return TinkersArmorAndPatternTest.ToolCore.class;
                    case "slimeknights.tconstruct.library.materials.Material": return Material.class;
                    case "slimeknights.tconstruct.library.utils.TinkerUtil":
                    case "slimeknights.tconstruct.library.utils.TagUtil": return Tags.class;
                    default: return super.loadClass(name);
                }
            }
        });
    }

    private static void assertName(ItemStack stack, String expected) {
        ConsistencyCheck.Result result = ConsistencyCheck.resolve(stack, Collections.singletonMap("en_us", dictionary));
        assertTrue(result.handOff());
        assertTrue(resolver.accepts(stack));
        ResolvedName name = resolver.resolveName(stack, result, "en_us", dictionary);
        assertEquals(expected, name.name());
        assertFalse(name.partial());
    }

    private static ItemStack bolt(String shown, String shaft, String head) {
        ItemStack stack = new ItemStack(new Bolt());
        NBTTagList slots = new NBTTagList();
        slots.func_74742_a(new NBTTagString(shaft));
        slots.func_74742_a(new NBTTagString(head));
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74782_a("slots", slots);
        tag.func_74778_a("shown", shown);
        stack.func_77982_d(tag);
        return stack;
    }

    @Test public void keepsShaftAndHeadInOrderIncludingDuplicates() {
        assertName(bolt("娜迦鱗片-鐵 弩箭核心", "test_naga", "test_iron"), "Naga Scale-Iron Bolt Core");
        assertName(bolt("鐵-鐵 弩箭核心", "test_iron", "test_iron"), "Iron-Iron Bolt Core");
        assertName(bolt("鐵 弩箭核心", "unknown", "test_iron"), "Iron Bolt Core");
    }

    @Test public void regularToolPartStillUsesItsCustomMaterialKey() {
        assertName(new ItemStack(new Part()), "Iron Part");
    }
}
