package com.starskyxiii.polyglottooltip.legacy.integration.jei;

import java.util.function.Predicate;

import mezz.jei.gui.ingredients.IIngredientListElement;
import mezz.jei.search.PrefixInfo;
import mezz.jei.search.TokenInfo;

/** HEI creates plain tokens for registry lookups and parses filter text separately. */
public final class HeiFilterToken extends TokenInfo {
    private HeiFilterToken(String text) {
        super(text, PrefixInfo.NO_PREFIX);
    }

    public static TokenInfo fromParsed(TokenInfo parsed) {
        return parsed != null && parsed.prefixInfo == PrefixInfo.NO_PREFIX && !parsed.token.isEmpty()
                ? new HeiFilterToken(parsed.token) : parsed;
    }

    public static Predicate<IIngredientListElement<?>> filter(TokenInfo token,
                                                              Predicate<IIngredientListElement<?>> nativeFilter) {
        return token instanceof HeiFilterToken ? JeiSearch.lowMemoryFilter(token.token, nativeFilter) : nativeFilter;
    }
}
