package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolvers;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

public class Tier1NameResolversTest {
    private final IntegrationGuard guard = new IntegrationGuard("fixture");
    private final Map<String, String> primary = new HashMap<>();
    private final Map<String, String> english = new HashMap<>();

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.func_151354_b();
    }

    private void key(String key, String shown, String translation) {
        primary.put(key, shown);
        english.put(key, translation);
    }

    private SecondaryDictionary dictionary(String code) {
        return SecondaryDictionary.load(code, (language, sink) -> {
            if (language.equals("en_us")) {
                english.forEach(sink);
            }
        });
    }

    private void check(NamesIntegration.CheckedResolver resolver, ItemStack stack, String shown, String translation)
            throws ReflectiveOperationException {
        assertTrue(resolver.accepts(stack));
        ResolvedName name = resolver.name(stack, shown, primary::get, dictionary("en_us"));
        assertNotNull(name);
        assertEquals(translation, name.name());
        assertFalse(name.partial());
        assertNull(resolver.name(stack, "Pack override", primary::get, dictionary("en_us")));
        ItemStack renamed = stack.func_77946_l().func_151001_c(shown);
        assertFalse(resolver.accepts(renamed));
    }

    @Test
    public void everyBannerUsesItsDyeKey() throws ReflectiveOperationException {
        BannerNameResolver resolver = new BannerNameResolver(guard);
        for (EnumDyeColor color : EnumDyeColor.values()) {
            String dye = color.func_176762_d();
            String shown = dye + "旗幟";
            String translation = dye + " banner";
            key("item.banner." + dye + ".name", shown, translation);
            ItemStack banner = new ItemStack(Items.field_179564_cE, 1, color.func_176767_b());
            check(resolver, banner, shown, translation);
            assertEquals(Collections.singletonList(translation),
                    resolver.name(banner, shown, primary::get, dictionary("fr_fr")).untranslated());
        }
    }

    public static class RingEffect {
        public final String name = "effect.moveSpeed";
    }

    public static class PotionRing extends Item {
        public static final RingEffect[] ALL_RINGS = {new RingEffect()};
    }

    public static class AdvancedRing extends PotionRing {}

    @Test
    public void ringsUseBothKeysForSubclassesAndBoundMetadata() throws ReflectiveOperationException {
        ActuallyAdditionsNameResolver resolver = new ActuallyAdditionsNameResolver(guard, PotionRing.class);
        for (Item ring : new Item[]{new PotionRing(), new AdvancedRing()}) {
            boolean advanced = ring instanceof AdvancedRing;
            String base = advanced ? "高级药水指环-" : "药水指环-";
            String translated = advanced ? "Advanced Ring of" : "Ring of";
            ring.func_77655_b(advanced ? "advanced" : "ring");
            key(ring.func_77658_a() + ".name", base, translated);
            key("effect.moveSpeed", "速度", "Speed");
            ItemStack stack = new ItemStack(ring);
            check(resolver, stack, base + " 速度", translated + " Speed");
            check(resolver, new ItemStack(ring, 1, PotionRing.ALL_RINGS.length), base, translated);
            english.remove("effect.moveSpeed");
            ResolvedName partial = resolver.name(stack, base + " 速度", primary::get, dictionary("en_us"));
            assertEquals(translated + " 速度", partial.name());
            assertEquals(Collections.singletonList("速度"), partial.untranslated());
        }
        Item negativeMeta = new PotionRing() {
            @Override public int getDamage(ItemStack stack) { return -1; }
        };
        assertNull(resolver.name(new ItemStack(negativeMeta), "速度", primary::get, dictionary("en_us")));
    }

    public static class Machine {
        public final String name = "extrautils2:crusher";
    }

    public static class MachineItem extends Item {
        public static Machine getMachineType(ItemStack stack) {
            return stack.func_77942_o() ? new Machine() : null;
        }

        public static String getDisplayName(Machine machine) {
            return machine == null ? "机器方块" : "粉碎机";
        }
    }

    @Test
    public void machineTypeHandlesBlankAndNamespacedKeys() throws ReflectiveOperationException {
        ExtraUtils2NameResolver resolver = new ExtraUtils2NameResolver(guard, MachineItem.class, MachineItem.class);
        key("machine.blank", "机器方块", "Machine Block");
        key("machine.extrautils2:crusher", "粉碎机", "Crusher");
        ItemStack stack = new ItemStack(new MachineItem());
        check(resolver, stack, "机器方块", "Machine Block");
        stack.func_190925_c("Type").func_74778_a("id", "extrautils2:crusher");
        check(resolver, stack, "粉碎机", "Crusher");
        assertEquals(Collections.singletonList("Crusher"),
                resolver.name(stack, "粉碎机", primary::get, dictionary("fr_fr")).untranslated());
    }

    public static class Upgrade extends Item {
        @Override public String func_77667_c(ItemStack stack) {
            return stack.func_77952_i() == 0 ? func_77658_a() : "enderio.darksteel.upgrade.empowered_one";
        }
    }

    @Test
    public void upgradesApplyTheLocalizedWrapperOnlyToInstalledUpgrades() throws ReflectiveOperationException {
        EnderIoUpgradeNameResolver resolver = new EnderIoUpgradeNameResolver(guard, Upgrade.class);
        Item upgrade = new Upgrade().func_77655_b("item_dark_steel_upgrade");
        String outer = upgrade.func_77658_a() + ".with";
        String inner = "enderio.darksteel.upgrade.empowered_one.name";
        key(upgrade.func_77658_a() + ".name", "空白玄鋼升級", "Blank Dark Steel Upgrade");
        key(outer, "玄鋼升級（%1$s）", "Dark Steel Upgrade \"%s\"");
        key(inner, "注能 I", "Empowered");
        check(resolver, new ItemStack(upgrade), "空白玄鋼升級", "Blank Dark Steel Upgrade");
        ItemStack stack = new ItemStack(upgrade, 1, 1);
        check(resolver, stack, "玄鋼升級（注能 I）", "Dark Steel Upgrade \"Empowered\"");
        english.remove(inner);
        ResolvedName partial = resolver.name(stack, "玄鋼升級（注能 I）", primary::get, dictionary("en_us"));
        assertEquals("Dark Steel Upgrade \"注能 I\"", partial.name());
        assertEquals(Collections.singletonList("注能 I"), partial.untranslated());
        english.put(inner, "Empowered");
        english.remove(outer);
        partial = resolver.name(stack, "玄鋼升級（注能 I）", primary::get, dictionary("en_us"));
        assertEquals("玄鋼升級（Empowered）", partial.name());
        assertTrue(partial.partial());
    }

    public static class Stone {
        public ItemBlock getItemBlock() {
            return new ItemBlock(Blocks.field_150348_b) {
                @Override public String func_77657_g(ItemStack stack) {
                    return "stone." + stack.func_77952_i();
                }
            };
        }
    }

    public static class Ore extends Block {
        public final Block baseOre;
        public final int baseOreMeta;

        Ore(Block ore, int meta) {
            super(Material.field_151576_e);
            baseOre = ore;
            baseOreMeta = meta;
        }

        public Stone baseStone() { return new Stone(); }

        public static class OreItem extends ItemBlock {
            OreItem(Ore ore) { super(ore); }
        }
    }

    @Test
    public void oreUsesStoneVariantAndBothOreBranches() throws ReflectiveOperationException {
        UndergroundBiomesNameResolver resolver = new UndergroundBiomesNameResolver(guard, Ore.OreItem.class);
        key("stone.3.name", "红花岗岩", "Red Granite");
        String iron = Blocks.field_150366_p.func_149739_a() + ".name";
        key(iron, "铁矿石", "Iron Ore");
        ItemStack simple = new ItemStack(new Ore.OreItem(new Ore(Blocks.field_150366_p, -1)), 1, 3);
        check(resolver, simple, "红花岗岩 铁矿石", "Red Granite Iron Ore");
        english.remove(iron);
        ResolvedName partial = resolver.name(simple, "红花岗岩 铁矿石", primary::get, dictionary("en_us"));
        assertEquals("Red Granite 铁矿石", partial.name());
        assertEquals(Collections.singletonList("铁矿石"), partial.untranslated());

        ItemStack target = new ItemStack(Blocks.field_150325_L, 1, 14);
        english.put(target.func_77973_b().func_77657_g(target) + ".name", "Red Wool");
        ItemStack variant = new ItemStack(new Ore.OreItem(new Ore(Blocks.field_150325_L, 14)), 1, 3);
        check(resolver, variant, "红花岗岩 " + target.func_82833_r(), "Red Granite Red Wool");
    }

    @Test
    public void wrappedOreResolvesThroughTheSharedItemNameLookup() throws ReflectiveOperationException {
        ItemBlock stone = (ItemBlock) Item.func_150898_a(Blocks.field_150348_b);
        Ore ore = new Ore(Blocks.field_150366_p, -1) {
            @Override public Stone baseStone() {
                return new Stone() {
                    @Override public ItemBlock getItemBlock() { return stone; }
                };
            }
        };
        ItemStack stack = new ItemStack(new Ore.OreItem(ore) {
            @Override public String func_77653_i(ItemStack target) {
                return NameParts.PRIMARY.apply(stone.func_77657_g(target) + ".name") + " "
                        + NameParts.PRIMARY.apply(ore.baseOre.func_149739_a() + ".name");
            }
        }, 1, 1);
        SecondaryDictionary chinese = SecondaryDictionary.load("zh_tw", (code, sink) -> {
            if ("zh_tw".equals(code)) {
                sink.accept(stone.func_77657_g(stack) + ".name", "花崗岩");
                sink.accept(ore.baseOre.func_149739_a() + ".name", "鐵礦石");
            }
        });
        UndergroundBiomesNameResolver resolver = new UndergroundBiomesNameResolver(guard, Ore.OreItem.class);
        Field field = SpecialItemNameResolvers.class.getDeclaredField("RESOLVERS");
        field.setAccessible(true);
        List<?> registered = (List<?>) field.get(null);
        SpecialItemNameResolvers.register(resolver);
        try {
            ResolvedName nested = NameParts.itemName(stack, "zh_tw", chinese);
            assertNotNull(nested);
            assertEquals("花崗岩 鐵礦石", nested.name());
            assertFalse(nested.partial());
        } finally {
            registered.remove(resolver);
        }
    }
}
