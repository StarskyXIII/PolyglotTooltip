package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.FluidSecondaryNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

final class BloodMagicNameResolver extends NamesIntegration.CheckedResolver {
    private static final String TIER = "tooltip.bloodmagic.tier";

    BloodMagicNameResolver(IntegrationGuard guard) throws ClassNotFoundException {
        this(guard, modClass("WayofTime.bloodmagic.item.block.ItemBlockBloodTank"));
    }

    BloodMagicNameResolver(IntegrationGuard guard, Class<?> item) {
        super(guard, item::isInstance);
    }

    @Override
    ResolvedName name(ItemStack stack, String shown, Function<String, String> primary, SecondaryDictionary dict) {
        String base = stack.func_77973_b().func_77657_g(stack) + ".name";
        int tier = stack.func_77952_i() + 1;
        String tierName = render(primary.apply(TIER), tier);
        NameParts.Joined parts = new NameParts.Joined(text -> null)
                .part(primary.apply(base), translation(base, dict)).text(" ")
                .part(tierName, formatted(tierName, TIER, tier, tier, primary, dict));
        FluidStack fluid = FluidStack.loadFluidStackFromNBT(stack.func_77978_p());
        if (fluid != null) {
            parts.text(" (").part(fluid.getLocalizedName(), ResolvedName.of(FluidSecondaryNames.forDictionary(fluid, dict)))
                    .text(")");
        }
        return parts.checked(shown);
    }
}
