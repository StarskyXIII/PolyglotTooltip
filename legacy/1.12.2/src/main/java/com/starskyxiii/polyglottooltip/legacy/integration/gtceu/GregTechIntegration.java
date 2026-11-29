package com.starskyxiii.polyglottooltip.legacy.integration.gtceu;

import java.util.List;

import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IngredientTooltips;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.FluidSecondaryNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolvers;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

public final class GregTechIntegration implements Integration, SpecialItemNameResolver {
    public static final String ID = "gtceu";
    public static final String MODID = "gregtech";

    static volatile IntegrationGuard active;

    private final IntegrationGuard guard;

    public GregTechIntegration(IntegrationGuard guard) {
        this.guard = guard;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modid() {
        return MODID;
    }

    @Override
    public void start() {
        active = guard;
        SpecialItemNameResolvers.register(this);
        FluidSecondaryNames.register((stack, actual) -> guard.call(() -> GregTechStacks.fluid(stack, actual), null));
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return guard.call(() -> GregTechStacks.accepts(stack.func_77973_b()), false);
    }

    @Override
    public String resolve(ItemStack stack, ConsistencyCheck.Result result, String languageCode,
                          SecondaryDictionary dictionary) {
        return guard.call(() -> {
            GregTechName name = GregTechStacks.item(stack, result.primary());
            return name != null && name.matches(result.primary(), GregTechName.PRIMARY)
                    ? name.translate(dictionary::get) : null;
        }, null);
    }

    public static List<String> fluidTooltip(List<String> lines, FluidStack stack) {
        if (stack == null || stack.getFluid() == null) {
            return lines;
        }
        return IngredientTooltips.withNames(active, lines, stack.getLocalizedName(), () -> FluidSecondaryNames.names(stack));
    }
}
