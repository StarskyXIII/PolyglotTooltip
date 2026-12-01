package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;

public class TinkersArmorAndPatternTest {
    public interface ToolPart {}
    public static class ArmorPart extends Item implements ToolPart {}
    public static class ToolCore extends Item {
        public int[] getRepairParts() { return new int[]{0}; }
    }
    public static class ArmorCore extends Item {
        public int[] getRepairParts() { return new int[]{1}; }
    }
    public static class CompositeArmor extends ArmorCore {
        @Override public int[] getRepairParts() { return new int[]{1, 0, 1}; }
    }
    public static class Pattern extends Item {
        public static Item getPartFromTag(ItemStack stack) { return stack.func_77942_o() ? new ArmorPart() : null; }
    }
    public static class Cast extends Pattern {}

    public enum Material {
        COBALT("cobalt"), IRON("iron");
        private final String id;
        Material(String id) { this.id = id; }
        public String getIdentifier() { return id; }
    }
    public static class MaterialTags {
        public static Material getMaterialFromStack(ItemStack stack) { return Material.IRON; }
        public static NBTTagList getBaseMaterialsTagList(ItemStack stack) { return new NBTTagList(); }
        public static List<Material> getMaterialsFromTagList(NBTTagList tags) {
            return Arrays.asList(Material.COBALT, Material.IRON);
        }
    }

    @BeforeClass
    public static void bootstrap() { Bootstrap.func_151354_b(); }

    private TinkersAccess access(boolean conarm) throws ReflectiveOperationException {
        Map<String, Class<?>> types = new HashMap<>();
        types.put("slimeknights.tconstruct.library.tools.IToolPart", ToolPart.class);
        types.put("slimeknights.tconstruct.library.tools.ToolCore", ToolCore.class);
        types.put("slimeknights.tconstruct.library.tools.Pattern", Pattern.class);
        types.put("slimeknights.tconstruct.library.materials.Material", Material.class);
        types.put("slimeknights.tconstruct.library.utils.TagUtil", MaterialTags.class);
        types.put("slimeknights.tconstruct.library.utils.TinkerUtil", MaterialTags.class);
        if (conarm) {
            types.put("c4.conarm.lib.armor.ArmorCore", ArmorCore.class);
        }
        return new TinkersAccess(new ClassLoader() {
            @Override public Class<?> loadClass(String name) throws ClassNotFoundException {
                return types.containsKey(name) ? types.get(name) : super.loadClass(name);
            }
        });
    }

    @Test
    public void armorUsesItsOwnRepairSlotsAndMaterialPrefix() throws Throwable {
        TinkersAccess access = access(true);
        ArmorCore helmet = new ArmorCore();
        assertTrue(access.isTool(helmet));
        Map<String, String> zh = new HashMap<>();
        Map<String, String> en = new HashMap<>();
        zh.put("helmet", "頭盔");
        en.put("helmet", "Helmet");
        zh.put("material.iron.prefix", "鐵%s");
        zh.put("material.iron.name", "鐵");
        en.put("material.iron.name", "Iron");
        zh.put("material.cobalt.name", "鈷");
        en.put("material.cobalt.name", "Cobalt");
        List<String> single = access.toolMaterials(new ItemStack(helmet));
        assertEquals("Iron Helmet", TinkersNameResolver.name(null, single, "helmet", "鐵頭盔", zh::get, en::get,
                text -> null).name());
        en.put("material.iron.prefix", "%s of Iron");
        assertEquals("Helmet of Iron", TinkersNameResolver.name(null, single, "helmet", "鐵頭盔", zh::get, en::get,
                text -> null).name());
        assertEquals("Iron-Cobalt Helmet", TinkersNameResolver.name(null,
                access.toolMaterials(new ItemStack(new CompositeArmor())), "helmet", "鐵-鈷 頭盔", zh::get, en::get,
                text -> null).name());
        ArmorPart part = new ArmorPart();
        assertTrue(access.isPart(part));
        assertEquals("iron", access.partMaterial(new ItemStack(part)));
    }

    @Test
    public void patternAndCastUseBlankAndPartKeysWithoutConarm() throws Throwable {
        TinkersAccess access = access(false);
        assertFalse(access.isTool(new ArmorCore()));
        assertTrue(access.isTool(new ToolCore()));
        Map<String, String> zh = new HashMap<>();
        Map<String, String> en = new HashMap<>();
        String blade = "item.tconstruct.knife_blade.name";
        zh.put(blade, "刀刃");
        en.put(blade, "Knife Blade");
        for (Item item : Arrays.asList(new Pattern(), new Cast())) {
            boolean cast = item instanceof Cast;
            String base = cast ? "item.tconstruct.cast" : "item.tconstruct.pattern";
            String chinese = cast ? "鑄模" : "模具";
            String english = cast ? "Cast" : "Pattern";
            zh.put(base + ".blank", "空白" + chinese);
            en.put(base + ".blank", "Blank " + english);
            zh.put(base + ".name", "%s" + chinese);
            en.put(base + ".name", "%s " + english);
            assertTrue(access.isPattern(item));
            ItemStack stack = new ItemStack(item);
            assertNull(access.patternPart(stack));
            assertEquals("Blank " + english, TinkersNameResolver.pattern(base, null, "空白" + chinese, zh::get, en::get));
            stack.func_77982_d(new net.minecraft.nbt.NBTTagCompound());
            assertTrue(access.patternPart(stack) instanceof ArmorPart);
            assertEquals("Knife Blade " + english, TinkersNameResolver.pattern(base, blade, "刀刃" + chinese,
                    zh::get, en::get));
            assertNull(TinkersNameResolver.pattern(base, blade, "自訂名稱", zh::get, en::get));
        }
    }
}
