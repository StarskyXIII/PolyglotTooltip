package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IStringSerializable;

public class Tier2AlchemyAndCrystalNamesTest {
    private final IntegrationGuard guard = new IntegrationGuard("fixture");
    private final Map<String, String> primary = new HashMap<>();
    private final Map<String, String> english = new HashMap<>();

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.func_151354_b();
    }

    private void key(String key, String cn, String en) {
        primary.put(key, cn);
        english.put(key, en);
    }

    private SecondaryDictionary dictionary(String language) {
        return SecondaryDictionary.load(language, (code, sink) -> {
            if (code.equals("en_us")) {
                english.forEach(sink);
            }
        });
    }

    private void check(NamesIntegration.CheckedResolver resolver, ItemStack stack, String shown, String expected)
            throws ReflectiveOperationException {
        assertTrue(resolver.accepts(stack));
        assertFalse(resolver.accepts(stack.func_77946_l().func_151001_c("Custom")));
        assertFalse(resolver.accepts(new ItemStack(new Item())));
        ResolvedName result = resolver.name(stack, shown, primary::get, dictionary("en_us"));
        assertNotNull(result);
        assertEquals(expected, result.name());
        assertFalse(result.partial());
        assertNull(resolver.name(stack, "Pack override", primary::get, dictionary("en_us")));
    }

    public static class Ingot extends Item {}

    public static class Registry {
        public static final Registry INSTANCE = new Registry();
        public Set<Integer> keys() { return new HashSet<>(Arrays.asList(1, 3, 4, 5)); }
        public Element get(int id) {
            if (id == 4) {
                throw new IllegalStateException("Fixture registry failure");
            }
            if (id == 5) {
                return null;
            }
            return new Element(id == 3 ? "lithium" : "hydrogen");
        }
    }

    public static class Element {
        private final String name;
        Element(String name) { this.name = name; }
        public String getName() { return name; }
    }

    @Test
    public void ingotsReadTheRegistryAndUseElementOneForUnknownMetadata() throws ReflectiveOperationException {
        AlchemistryNameResolver resolver = new AlchemistryNameResolver(guard, Ingot.class, Registry.class);
        key("item.alchemistry:ingot_lithium.name", "锂锭", "Lithium Ingot");
        key("item.alchemistry:ingot_hydrogen.name", "氢锭", "Hydrogen Ingot");
        Ingot ingot = new Ingot();
        check(resolver, new ItemStack(ingot, 1, 3), "锂锭", "Lithium Ingot");
        check(resolver, new ItemStack(ingot, 1, 999), "氢锭", "Hydrogen Ingot");
        assertNull(resolver.name(new ItemStack(ingot, 1, 5), "override", primary::get, dictionary("en_us")));
        english.clear();
        assertNull(resolver.name(new ItemStack(ingot, 1, 3), "锂锭", primary::get, dictionary("en_us")));
        ItemStack broken = new ItemStack(ingot, 1, 4);
        assertThrows(IllegalStateException.class, () -> resolver.resolveName(broken,
                ConsistencyCheck.resolve(broken, Collections.emptyMap()), "en_us", dictionary("en_us")));
        assertEquals(1, guard.failures());
    }

    public static class Crystal extends Item {
        private final boolean postfix;
        Crystal(String name, boolean postfix) {
            func_77655_b(name);
            this.postfix = postfix;
        }
    }

    public static class Cluster extends Item {}
    public static class Cluster2 extends Item {}
    public static class Statue extends Item {
        @Override
        public String func_77667_c(ItemStack stack) { return "tile.statue." + stack.func_77952_i(); }
    }

    public static class Types {
        public static IStringSerializable byMetadata(int meta) { return () -> meta == 15 ? "gold" : "iron"; }
    }

    public static class Types2 {
        public static IStringSerializable byMetadata(int meta) { return () -> meta == 11 ? "beryl" : "tin"; }
    }

    private AbyssalCraftNameResolver abyssal() throws ReflectiveOperationException {
        return new AbyssalCraftNameResolver(guard, Crystal.class, Cluster.class, Cluster2.class, Statue.class,
                new String[]{"Iron", "Beryl"}, Types.class, Types2.class);
    }

    @Test
    public void crystalItemsSelectDirectOrPostfixNamesAndCheckBounds() throws ReflectiveOperationException {
        AbyssalCraftNameResolver resolver = abyssal();
        key("item.crystal.Iron.name", "结晶铁", "Crystallized Iron");
        key("item.crystal.Beryl.name", "结晶绿柱石", "Crystallized Beryl");
        key("crystalshard.postfix", "%s碎片", "%1$s Shard");
        key("crystalfragment.postfix", "%s碎块", "%s Fragment");
        check(resolver, new ItemStack(new Crystal("crystal", false)), "结晶铁", "Crystallized Iron");
        check(resolver, new ItemStack(new Crystal("crystalshard", true)), "结晶铁碎片", "Crystallized Iron Shard");
        Crystal fragment = new Crystal("crystalfragment", true);
        check(resolver, new ItemStack(fragment, 1, 1), "结晶绿柱石碎块", "Crystallized Beryl Fragment");
        Crystal invalid = new Crystal("crystal", false) {
            @Override public int getDamage(ItemStack stack) { return -1; }
        };
        assertNull(resolver.name(new ItemStack(invalid), "override", primary::get, dictionary("en_us")));
        assertNull(resolver.name(new ItemStack(fragment, 1, 2), "override", primary::get, dictionary("en_us")));
    }

    @Test
    public void eachClusterUsesItsOwnMetadataTableIncludingOutOfRangeFallback() throws ReflectiveOperationException {
        AbyssalCraftNameResolver resolver = abyssal();
        key("crystalcluster.postfix", "%s簇", "%s Cluster");
        for (String type : Arrays.asList("Gold", "Iron", "Tin", "Beryl")) {
            key("item.crystal." + type + ".name", type, type);
        }
        check(resolver, new ItemStack(new Cluster(), 1, 15), "Gold簇", "Gold Cluster");
        check(resolver, new ItemStack(new Cluster(), 1, 16), "Iron簇", "Iron Cluster");
        check(resolver, new ItemStack(new Cluster2(), 1, 11), "Beryl簇", "Beryl Cluster");
        check(resolver, new ItemStack(new Cluster2(), 1, 12), "Tin簇", "Tin Cluster");
    }

    @Test
    public void statueUsesBaseKeyAndTemplateSpacingAndReportsMissingKeys() throws ReflectiveOperationException {
        AbyssalCraftNameResolver resolver = abyssal();
        key("decorativestatue.prefix", "装饰用%s", "Decorative %s");
        key("tile.statue.6.name", "雕像", "Statue");
        ItemStack statue = new ItemStack(new Statue(), 1, 6);
        check(resolver, statue, "装饰用雕像", "Decorative Statue");
        assertTrue(resolver.name(statue, "装饰用雕像", primary::get, dictionary("fr_fr")).partial());
        SecondaryDictionary noBase = SecondaryDictionary.load("fr_fr", (code, sink) -> {
            if (code.equals("fr_fr")) {
                sink.accept("decorativestatue.prefix", "%s!");
            } else {
                english.forEach(sink);
            }
        });
        assertEquals(Collections.singletonList("Statue"),
                resolver.name(statue, "装饰用雕像", primary::get, noBase).untranslated());
        assertNull(resolver.name(new ItemStack(new Statue(), 1, 16), "装饰用雕像", primary::get, dictionary("en_us")));
        english.remove("decorativestatue.prefix");
        assertNull(resolver.name(statue, "装饰用雕像", primary::get, dictionary("en_us")));
        english.put("decorativestatue.prefix", "%2$s");
        assertNull(resolver.name(statue, "装饰用雕像", primary::get, dictionary("en_us")));
        english.put("decorativestatue.prefix", "Decorative %s");
        english.remove("tile.statue.6.name");
        assertNull(resolver.name(statue, "装饰用雕像", primary::get, dictionary("en_us")));
    }
}
