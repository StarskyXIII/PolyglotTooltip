package com.starskyxiii.polyglottooltip.legacy.integration.names;

import static org.junit.Assert.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IStringSerializable;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public class Tier2DynamicNamesTest {
    private final Map<String, String> source = new HashMap<>();
    private final Map<String, String> target = new HashMap<>();
    private final IntegrationGuard guard = new IntegrationGuard("fixture");

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.func_151354_b();
    }

    private void key(String key, String primary, String secondary) {
        source.put(key, primary);
        target.put(key, secondary);
    }

    private SecondaryDictionary dictionary() {
        return SecondaryDictionary.load("en_us", (code, sink) -> target.forEach(sink));
    }

    private void check(NamesIntegration.CheckedResolver resolver, ItemStack stack, String shown, String expected)
            throws ReflectiveOperationException {
        assertTrue(resolver.accepts(stack));
        ResolvedName result = resolver.name(stack, shown, source::get, dictionary());
        assertNotNull(result);
        assertEquals(expected, result.name());
        assertFalse(result.partial());
        assertNull(resolver.name(stack, "Custom label", source::get, dictionary()));
        assertFalse(resolver.accepts(stack.func_77946_l().func_151001_c("Renamed")));
    }

    private static ItemStack tag(ItemStack stack, String key, String value) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74778_a(key, value);
        stack.func_77982_d(tag);
        return stack;
    }

    public static class Trophy extends Item {
        public static TrophyEntity getTrophy(ItemStack stack) {
            return stack.func_77942_o() ? new TrophyEntity() : null;
        }
    }

    public static class TrophyEntity {
        public String translationKey() { return "entity.Wolf.name"; }
    }

    public static class Glyph extends Item {
        public static final int DEFAULT_CHAR_INDEX = 63;
        public static char getChar(int index) { return index == 37 ? '%' : '?'; }
    }

    @Test
    public void openBlocksUsesTrophyLookupAndCharacterMetadata() throws ReflectiveOperationException {
        OpenBlocksNameResolver resolver = new OpenBlocksNameResolver(guard, Trophy.class, Glyph.class);
        ItemStack trophy = new ItemStack(new Trophy().func_77655_b("trophy"));
        key("item.trophy.name", "Statue", "Trophy");
        key("item.trophy.entity.name", "%1$s statue", "%s Trophy");
        key("entity.Wolf.name", "Loup", "Wolf");
        check(resolver, trophy, "Statue", "Trophy");
        check(resolver, tag(trophy, "entity", "Wolf"), "Loup statue", "Wolf Trophy");
        target.remove("entity.Wolf.name");
        assertEquals(Collections.singletonList("Loup"),
                resolver.name(trophy, "Loup statue", source::get, dictionary()).untranslated());

        Item glyph = new Glyph().func_77655_b("glyph");
        key("item.glyph.name", "Symbol", "Glyph");
        check(resolver, new ItemStack(glyph, 1, 63), "Symbol", "Glyph");
        ItemStack percent = new ItemStack(glyph, 1, 37);
        assertNull(resolver.name(percent, "Symbol", source::get, dictionary()));
        key("item.openblocks.glyph.with_char", "[%c]", "'%1$c' Glyph");
        check(resolver, percent, "[%]", "'%' Glyph");
        check(resolver, new ItemStack(glyph, 1, 256), "[?]", "'?' Glyph");
        target.remove("item.openblocks.glyph.with_char");
        assertNull(resolver.name(percent, "[%]", source::get, dictionary()));
        target.put("item.openblocks.glyph.with_char", "%d");
        assertNull(resolver.name(percent, "[%]", source::get, dictionary()));
    }

    public static class Shader extends Item {
        public String getShaderName(ItemStack stack) {
            return stack.func_77942_o() ? stack.func_77978_p().func_74779_i("shader_type") : "Twilight";
        }
    }
    public static class Miniature extends Item {}
    public static class Boss extends Item {}
    public static class Bag extends Item {
        @SuppressWarnings("deprecation")
        @Override public EnumRarity func_77613_e(ItemStack stack) {
            if (!stack.func_77942_o()) {
                stack.func_77982_d(new NBTTagCompound());
            }
            return "rare".equals(stack.func_77978_p().func_74779_i("shader_rarity")) ? EnumRarity.RARE : EnumRarity.COMMON;
        }
    }

    @Test
    public void twilightUsesRegistryVariantsShaderFallbackAndLiteralRarity() throws ReflectiveOperationException {
        IStringSerializable[] variants = {() -> "Tower", () -> "Lich"};
        TwilightForestNameResolver resolver = new TwilightForestNameResolver(guard, Boss.class, Miniature.class,
                Shader.class, Bag.class, variants, variants);
        key("item.model", "[%s]", "Miniature %s");
        key("structure.tower.name", "Tour", "Tower");
        check(resolver, new ItemStack(new Miniature().func_77655_b("model"), 1, 2), "[Tour]", "Miniature Tower");
        key("item.boss", "[%s]", "%s Trophy");
        key("entity.twilightforest.lich.name", "Liche", "Lich");
        check(resolver, new ItemStack(new Boss().func_77655_b("boss"), 1, 3), "[Liche]", "Lich Trophy");
        ItemStack invalid = new ItemStack(new Boss() {
            @Override public int getMetadata(ItemStack stack) { return -1; }
        });
        assertNull(resolver.name(invalid, "Invalid", source::get, dictionary()));

        ItemStack shader = new ItemStack(new Shader().func_77655_b("shader"));
        key("item.shader", "[%s]", "Shader %s");
        check(resolver, shader, "[Twilight]", "Shader Twilight");
        tag(shader, "shader_type", "Ice Queen");
        key("twilightforest.shader.ice_queen", "Reine", "Queen");
        check(resolver, shader, "[Reine]", "Shader Queen");
        source.remove("twilightforest.shader.ice_queen");
        check(resolver, shader, "[Ice Queen]", "Shader Queen");
        target.remove("twilightforest.shader.ice_queen");
        check(resolver, shader, "[Ice Queen]", "Shader Ice Queen");
        ItemStack bag = new ItemStack(new Bag().func_77655_b("bag"));
        key("item.bag", "[%s]", "%s bag");
        check(resolver, bag, "[Common]", "Common bag");
        assertFalse(bag.func_77942_o());
        check(resolver, tag(bag, "shader_rarity", "rare"), "[Rare]", "Rare bag");
        assertFalse(new TwilightForestNameResolver(guard, Boss.class, Miniature.class, null, null, variants, variants)
                .accepts(bag));
    }

    @Test
    public void bloodTankIncludesItsRootFluidExactlyOnce() throws ReflectiveOperationException {
        Item tank = new Item().func_77655_b("tank");
        BloodMagicNameResolver resolver = new BloodMagicNameResolver(guard, Item.class);
        key("item.tank.name", "Cuve", "Tank");
        key("tooltip.bloodmagic.tier", "%1$d niveaux", "Tier %s");
        ItemStack stack = new ItemStack(tank, 1, 15);
        check(resolver, stack, "Cuve 16 niveaux", "Tank Tier 16");
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1000);
        NBTTagCompound contents = water.writeToNBT(new NBTTagCompound());
        stack.func_77982_d(contents);
        key(water.getFluid().getBlock().func_149739_a() + ".name", water.getLocalizedName(), "Water");
        check(resolver, stack, "Cuve 16 niveaux (" + water.getLocalizedName() + ")", "Tank Tier 16 (Water)");
        NBTTagCompound nested = new NBTTagCompound();
        nested.func_74782_a("Fluid", contents);
        stack.func_77982_d(nested);
        check(resolver, stack, "Cuve 16 niveaux", "Tank Tier 16");
        target.remove("tooltip.bloodmagic.tier");
        assertTrue(resolver.name(stack, "Cuve 16 niveaux", source::get, dictionary()).partial());
    }

    public static class Bullets {
        public static String handleLeagcyNames(String id) { return "OLD".equals(id) ? "new" : id; }
        public static Bullets getBullet(String id) { return "new".equals(id) ? new Bullets() : null; }
        public String getTranslationKey(ItemStack stack, String base) {
            return base + (stack.func_77978_p().func_74767_n("special") ? ".special" : "");
        }
    }

    @Test
    public void ieHandlesCasingLegacyAliasesAndBulletSpecificKeys() throws ReflectiveOperationException {
        ImmersiveEngineeringNameResolver resolver = new ImmersiveEngineeringNameResolver(guard, Item.class, Bullets.class);
        Item item = new Item();
        assertNull(resolver.name(new ItemStack(item), "Casing", source::get, dictionary()));
        ItemStack bullet = new ItemStack(item, 1, 2);
        assertNull(resolver.name(bullet, "Bullet", source::get, dictionary()));
        tag(bullet, "bullet", "OLD").func_77978_p().func_74757_a("special", true);
        key("item.immersiveengineering.bullet.new.special.name", "Spécial", "Special");
        check(resolver, bullet, "Spécial", "Special");
        tag(bullet, "bullet", "unknown");
        assertNull(resolver.name(bullet, "unknown", source::get, dictionary()));
        key("item.immersiveengineering.bullet.unknown.name", "Cartouche", "Cartridge");
        check(resolver, bullet, "Cartouche", "Cartridge");
    }

    public static class BrokenTrophy extends Item {
        public static TrophyEntity getTrophy(ItemStack stack) { throw new IllegalStateException("Broken registry"); }
    }

    @Test
    public void reflectiveFailuresReachTheGuardAndDispatcher() throws ReflectiveOperationException {
        OpenBlocksNameResolver resolver = new OpenBlocksNameResolver(guard, BrokenTrophy.class, Glyph.class);
        ItemStack stack = new ItemStack(new BrokenTrophy());
        ConsistencyCheck.Result shown = ConsistencyCheck.resolve(stack, Collections.emptyMap());
        assertThrows(IllegalStateException.class, () -> resolver.resolveName(stack, shown, "en_us", dictionary()));
        assertEquals(1, guard.failures());
    }
}
