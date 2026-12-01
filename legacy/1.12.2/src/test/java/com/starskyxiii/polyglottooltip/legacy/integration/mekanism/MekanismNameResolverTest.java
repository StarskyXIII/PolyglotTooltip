package com.starskyxiii.polyglottooltip.legacy.integration.mekanism;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class MekanismNameResolverTest {
    public enum Tier {
        BASIC("Basic"), CREATIVE("Creative");
        final String name;
        Tier(String name) { this.name = name; }
        public String getSimpleName() { return name; }
    }
    public static class FactoryTier {
        public Tier getBaseTier() { return Tier.BASIC; }
    }
    public enum MachineType {
        FACTORY(new FactoryTier()), FLUID_TANK(null), OTHER(null);
        public final FactoryTier factoryTier;
        MachineType(FactoryTier tier) { factoryTier = tier; }
        public static MachineType get(ItemStack stack) { return ((Machine) stack.func_77973_b()).type; }
    }
    public interface TierItem {
        default Tier getBaseTier(ItemStack stack) { return Tier.CREATIVE; }
    }
    public static class GasTank extends Item implements TierItem {}
    public static class Cube extends Item implements TierItem {}
    public static class Recipe {
        public String getTranslationKey() { return "Smelting"; }
    }
    public static class Machine extends Item implements TierItem {
        final MachineType type;
        Machine(MachineType type) { this.type = type; }
        public Recipe getRecipeTypeOrNull(ItemStack stack) { return new Recipe(); }
    }
    public static class Color {
        public final String unlocalizedName = "indigo";
        public final String dyeName = "LightBlue";
    }
    public static class Balloon extends Item {
        public Color getColor(ItemStack stack) { return new Color(); }
        @Override public String func_77667_c(ItemStack stack) { return "item.Balloon"; }
    }

    private static ClassLoader loader;
    private static MekanismNameResolver resolver;
    private IntegrationGuard previous;
    private boolean previouslyRegistered;
    @BeforeClass public static void setup() throws Exception {
        Bootstrap.func_151354_b();
        loader = new ClassLoader() {
            @Override public Class<?> loadClass(String name) throws ClassNotFoundException {
                switch (name) {
                    case "mekanism.common.item.ItemBlockGasTank": return GasTank.class;
                    case "mekanism.common.item.ItemBlockEnergyCube": return Cube.class;
                    case "mekanism.common.item.ItemBlockMachine": return Machine.class;
                    case "mekanism.common.item.ItemBalloon": return Balloon.class;
                    case "mekanism.common.tier.BaseTier": return Tier.class;
                    case "mekanism.common.base.ITierItem": return TierItem.class;
                    case "mekanism.common.block.states.BlockStateMachine$MachineType": return MachineType.class;
                    case "mekanism.common.tier.FactoryTier": return FactoryTier.class;
                    case "mekanism.common.base.IFactory$RecipeType": return Recipe.class;
                    case "mekanism.api.EnumColor": return Color.class;
                    default: return super.loadClass(name);
                }
            }
        };
        resolver = new MekanismNameResolver(loader);
    }

    @Before public void enable() {
        previous = MekanismIntegration.active;
        previouslyRegistered = MekanismIntegration.resolverRegistered;
        MekanismIntegration.active = new IntegrationGuard("test");
        MekanismIntegration.resolverRegistered = false;
    }

    @After public void restore() {
        MekanismIntegration.active = previous;
        MekanismIntegration.resolverRegistered = previouslyRegistered;
    }

    @Test public void repeatedStartsRegisterOnceAndUseTheLatestGuard() {
        List<MekanismNameResolver> registered = new ArrayList<>();
        Consumer<MekanismNameResolver> register = registered::add;
        MekanismIntegration first = new MekanismIntegration(new IntegrationGuard("first"), loader, register);
        first.start();
        first.start();
        assertEquals(1, registered.size());
        MekanismNameResolver installed = registered.get(0);
        ItemStack stack = new ItemStack(new GasTank());
        assertTrue(installed.accepts(stack));

        IntegrationGuard next = new IntegrationGuard("next", (message, error) -> {});
        new MekanismIntegration(next, loader, register).start();
        for (int i = 0; i < IntegrationGuard.FAILURE_LIMIT; i++) {
            next.run(() -> { throw new IllegalStateException("test failure"); });
        }
        assertFalse(installed.accepts(stack));
        ConsistencyCheck.Result result = ConsistencyCheck.resolve(stack, Collections.emptyMap());
        assertNotNull(result.key());
        assertNotNull(result.primary());
        assertNull(installed.resolve(stack, result, "en_us", null));

        first.start();
        assertTrue(installed.accepts(stack));
        assertEquals(Collections.singletonList(installed), registered);
    }

    private static MekanismNameResolver.Keys keys(Item item, String base) throws Throwable {
        ItemStack stack = new ItemStack(item);
        assertTrue(resolver.accepts(stack));
        return resolver.keys(stack, base);
    }

    @Test public void looksUpTanksAndCubesByTier() throws Throwable {
        checkTier(new GasTank(), "GasTank", "氣體儲罐", "Gas Tank");
        checkTier(new Cube(), "EnergyCube", "能量立方", "Energy Cube");
        checkTier(new Machine(MachineType.FLUID_TANK), "FluidTank", "流體儲罐", "Fluid Tank");
        assertNull(keys(new Machine(MachineType.OTHER), "tile.Other.name"));
    }

    private static void checkTier(Item item, String type, String zh, String en) throws Throwable {
        String key = "tile." + type + "Creative.name";
        MekanismNameResolver.Keys keys = keys(item, "tile." + type + ".name");
        assertEquals(en, keys.checked(zh, Collections.singletonMap(key, "§d" + zh)::get,
                Collections.singletonMap(key, en)::get));
    }

    @Test public void checksWholeAndComponentFactoryNamesPerLanguage() throws Throwable {
        String base = "tile.MachineBlock.Factory.name";
        MekanismNameResolver.Keys keys = keys(new Machine(MachineType.FACTORY), base);
        Map<String, String> zh = new HashMap<>();
        zh.put("tier.Basic", "§a基礎");
        zh.put("gui.factory.Smelting", "熔煉");
        zh.put(base, "工廠");
        Map<String, String> en = new HashMap<>();
        en.put("tier.Basic", "Basic");
        en.put("gui.factory.Smelting", "Smelting");
        en.put(base, "Factory");
        assertEquals("Basic Smelting Factory", keys.checked("基礎 熔煉 工廠", zh::get, en::get));
        assertNull(keys.checked("基礎 粉碎 工廠", zh::get, en::get));
        en.put("tile.BasicSmeltingFactory", "Factory Override");
        assertEquals("Factory Override", keys.checked("基礎 熔煉 工廠", zh::get, en::get));
        zh.put("tile.BasicSmeltingFactory", "熔煉廠");
        assertNull(keys.checked("基礎 熔煉 工廠", zh::get, en::get));
        assertEquals("Factory Override", keys.checked("熔煉廠", zh::get, en::get));
    }

    @Test public void usesBalloonDyeAndColorSpecificOverride() throws Throwable {
        MekanismNameResolver.Keys keys = keys(new Balloon(), "item.Balloon.name");
        Map<String, String> zh = new HashMap<>();
        zh.put("dye.indigo", "淺藍色");
        zh.put("tooltip.balloon", "氣球");
        Map<String, String> en = new HashMap<>();
        en.put("tooltip.balloon", "Balloon");
        assertNull(keys.checked("淺藍色 氣球", zh::get, en::get));
        en.put("dye.indigo", "Light Blue");
        assertEquals("Light Blue Balloon", keys.checked("§b淺藍色 氣球", zh::get, en::get));
        en.put("item.Balloon.LightBlue", "Sky Balloon");
        assertEquals("Sky Balloon", keys.checked("淺藍色 氣球", zh::get, en::get));
    }

    @Test public void skipsAnvilNamesEvenWhenTheyMatchTheOriginalName() {
        ItemStack stack = new ItemStack(new GasTank());
        stack.func_151001_c(stack.func_82833_r());
        ConsistencyCheck.Result check = ConsistencyCheck.resolve(stack, Collections.emptyMap());
        assertNull(resolver.resolve(stack, check, "en_us", null));
    }

    @Test public void missingModSkipsRegistrationAndKeepsGasGuardActive() {
        IntegrationGuard guard = new IntegrationGuard("mekanism");
        new MekanismIntegration(guard).start();
        assertSame(guard, MekanismIntegration.active);
        assertTrue(guard.active());
        assertFalse(MekanismIntegration.resolverRegistered);
    }
}
