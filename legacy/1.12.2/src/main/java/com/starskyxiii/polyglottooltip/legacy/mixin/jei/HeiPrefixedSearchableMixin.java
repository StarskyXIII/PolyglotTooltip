package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiSecondaryIndex;
import mezz.jei.search.GeneralizedSuffixTree;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Pseudo
@Mixin(targets = "mezz.jei.search.PrefixedSearchable", remap = false)
public abstract class HeiPrefixedSearchableMixin implements HeiSecondaryIndex {
    @Unique private volatile GeneralizedSuffixTree<Object> polyglot$tokens;

    @Override
    public void polyglot$setTokens(GeneralizedSuffixTree<Object> tokens) {
        polyglot$tokens = tokens;
    }

    @Inject(method = "getSearchResults", at = @At("RETURN"))
    private void polyglot$addResults(String token, Set<Object> results, CallbackInfo ci) {
        if (polyglot$tokens != null) {
            polyglot$tokens.getSearchResults(token, results);
        }
    }
}
