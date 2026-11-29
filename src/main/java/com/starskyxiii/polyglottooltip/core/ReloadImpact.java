package com.starskyxiii.polyglottooltip.core;

import java.util.List;

public enum ReloadImpact {
    NONE, SEARCH_ONLY, FULL_LANGUAGE_RELOAD;

    public static ReloadImpact between(List<? extends String> before, boolean oldMatching,
                                       List<? extends String> after, boolean newMatching) {
        if (!before.equals(after)) {
            return FULL_LANGUAGE_RELOAD;
        }
        return oldMatching == newMatching ? NONE : SEARCH_ONLY;
    }
}
