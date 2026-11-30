package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.JeiSearch;

import mezz.jei.gui.ingredients.IIngredientListElement;
import mezz.jei.search.PrefixInfo;

@Pseudo
@Mixin(targets = "mezz.jei.search.ElementSearchLowMem", remap = false)
public abstract class HeiLowMemorySearchMixin {
    @ModifyReturnValue(method = "matches", at = @At("RETURN"), require = 0)
    private static boolean polyglot$matchName(boolean matched, String token, PrefixInfo prefix,
                                              IIngredientListElement<?> element) {
        return JeiSearch.matchesLowMemory(matched, token, prefix == PrefixInfo.NO_PREFIX, element);
    }
}
