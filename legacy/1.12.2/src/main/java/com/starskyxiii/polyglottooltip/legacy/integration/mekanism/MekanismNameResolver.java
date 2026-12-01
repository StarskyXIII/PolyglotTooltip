package com.starskyxiii.polyglottooltip.legacy.integration.mekanism;

import static java.lang.invoke.MethodType.methodType;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;

final class MekanismNameResolver implements SpecialItemNameResolver {
    private final Class<?> gasTank;
    private final Class<?> energyCube;
    private final Class<?> machine;
    private final Class<?> balloon;
    private final MethodHandle baseTier;
    private final MethodHandle simpleName;
    private final MethodHandle machineType;
    private final MethodHandle factoryTier;
    private final MethodHandle factoryBaseTier;
    private final MethodHandle recipeType;
    private final MethodHandle recipeKey;
    private final MethodHandle color;
    private final MethodHandle dyeName;
    private final MethodHandle colorKey;

    MekanismNameResolver(ClassLoader loader) throws ReflectiveOperationException {
        gasTank = loader.loadClass("mekanism.common.item.ItemBlockGasTank");
        energyCube = loader.loadClass("mekanism.common.item.ItemBlockEnergyCube");
        machine = loader.loadClass("mekanism.common.item.ItemBlockMachine");
        balloon = loader.loadClass("mekanism.common.item.ItemBalloon");
        Class<?> tier = loader.loadClass("mekanism.common.tier.BaseTier");
        Class<?> tierItem = loader.loadClass("mekanism.common.base.ITierItem");
        Class<?> type = loader.loadClass("mekanism.common.block.states.BlockStateMachine$MachineType");
        Class<?> factory = loader.loadClass("mekanism.common.tier.FactoryTier");
        Class<?> recipe = loader.loadClass("mekanism.common.base.IFactory$RecipeType");
        Class<?> enumColor = loader.loadClass("mekanism.api.EnumColor");
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        baseTier = lookup.findVirtual(tierItem, "getBaseTier", methodType(tier, ItemStack.class));
        simpleName = lookup.findVirtual(tier, "getSimpleName", methodType(String.class));
        machineType = lookup.findStatic(type, "get", methodType(type, ItemStack.class));
        factoryTier = lookup.findGetter(type, "factoryTier", factory);
        factoryBaseTier = lookup.findVirtual(factory, "getBaseTier", methodType(tier));
        recipeType = lookup.findVirtual(machine, "getRecipeTypeOrNull", methodType(recipe, ItemStack.class));
        recipeKey = lookup.findVirtual(recipe, "getTranslationKey", methodType(String.class));
        color = lookup.findVirtual(balloon, "getColor", methodType(enumColor, ItemStack.class));
        dyeName = lookup.findGetter(enumColor, "dyeName", String.class);
        colorKey = lookup.findGetter(enumColor, "unlocalizedName", String.class);
    }

    private static boolean active() {
        IntegrationGuard guard = MekanismIntegration.active;
        return guard != null && guard.active();
    }

    @Override
    public boolean accepts(ItemStack stack) {
        Item item = stack.func_77973_b();
        return active() && (gasTank.isInstance(item) || energyCube.isInstance(item)
                || machine.isInstance(item) || balloon.isInstance(item));
    }

    @Override
    @SuppressWarnings("deprecation")
    public String resolve(ItemStack stack, ConsistencyCheck.Result result, String languageCode,
                          SecondaryDictionary dictionary) {
        if (result.key() == null || result.primary() == null || !active()) {
            return null;
        }
        try {
            Keys keys = keys(stack, result.key());
            return keys == null ? null : keys.checked(result.primary(),
                    key -> I18n.func_94522_b(key) ? I18n.func_74838_a(key) : null, dictionary::get);
        } catch (Throwable error) {
            if (error instanceof Error && !(error instanceof LinkageError)) {
                throw (Error) error;
            }
            // The resolver registry logs failures once and continues with the next resolver.
            throw new IllegalStateException("Could not read the Mekanism item name", error);
        }
    }

    Keys keys(ItemStack stack, String baseKey) throws Throwable {
        Item item = stack.func_77973_b();
        if (balloon.isInstance(item)) {
            Object value = color.invoke(item, stack);
            return new Keys(item.func_77667_c(stack) + "." + (String) dyeName.invoke(value),
                    "dye." + (String) colorKey.invoke(value), "tooltip.balloon");
        }
        String prefix;
        if (gasTank.isInstance(item)) {
            prefix = "tile.GasTank";
        } else if (energyCube.isInstance(item)) {
            prefix = "tile.EnergyCube";
        } else if (machine.isInstance(item)) {
            Enum<?> type = (Enum<?>) machineType.invoke(stack);
            if (type == null) {
                return null;
            }
            Object factory = factoryTier.invoke(type);
            if (factory != null) {
                Object recipe = recipeType.invoke(item, stack);
                if (recipe == null) {
                    return null;
                }
                String tier = (String) simpleName.invoke(factoryBaseTier.invoke(factory));
                String name = (String) recipeKey.invoke(recipe);
                return new Keys("tile." + tier + name + "Factory", "tier." + tier, "gui.factory." + name, baseKey);
            }
            if (!"FLUID_TANK".equals(type.name())) {
                return null;
            }
            prefix = "tile.FluidTank";
        } else {
            return null;
        }
        return new Keys(prefix + (String) simpleName.invoke(baseTier.invoke(item, stack)) + ".name");
    }

    static final class Keys {
        private final String whole;
        private final String[] parts;

        Keys(String whole, String... parts) {
            this.whole = whole;
            this.parts = parts;
        }

        String checked(String shown, Function<String, String> primary, Function<String, String> secondary) {
            String expected = render(primary);
            return expected != null && expected.equals(SecondaryNames.plain(shown)) ? render(secondary) : null;
        }

        private String render(Function<String, String> language) {
            String direct = language.apply(whole);
            if (direct != null) {
                return SecondaryNames.plain(direct);
            }
            if (parts.length == 0) {
                return null;
            }
            StringBuilder name = new StringBuilder();
            for (String key : parts) {
                String part = language.apply(key);
                if (part == null) {
                    return null;
                }
                if (name.length() > 0) {
                    name.append(' ');
                }
                name.append(part);
            }
            return SecondaryNames.plain(name.toString());
        }
    }
}
