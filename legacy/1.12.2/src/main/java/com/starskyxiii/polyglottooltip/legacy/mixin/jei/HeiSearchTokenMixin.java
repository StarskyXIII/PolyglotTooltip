package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiFilterToken;

import mezz.jei.search.TokenInfo;

@Pseudo
@Mixin(targets = "mezz.jei.search.SearchToken", remap = false)
public abstract class HeiSearchTokenMixin {
    @ModifyExpressionValue(method = "parseSearchToken", at = @At(value = "INVOKE",
            target = "Lmezz/jei/search/TokenInfo;parseRawToken(Ljava/lang/String;)Lmezz/jei/search/TokenInfo;"))
    private static TokenInfo polyglot$filterToken(TokenInfo parsed) {
        return HeiFilterToken.fromParsed(parsed);
    }
}
