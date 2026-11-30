package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.sugar.Local;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiFilterToken;

import mezz.jei.gui.ingredients.IIngredientListElement;
import mezz.jei.search.TokenInfo;

@Pseudo
@Mixin(targets = "mezz.jei.search.ElementSearchLowMem", remap = false)
public abstract class HeiLowMemorySearchMixin {
    @ModifyArg(method = "getSearchResults", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Predicate<IIngredientListElement<?>> polyglot$filterNames(Predicate<IIngredientListElement<?>> nativeFilter,
                                                                    @Local(argsOnly = true) TokenInfo token) {
        return HeiFilterToken.filter(token, nativeFilter);
    }
}
