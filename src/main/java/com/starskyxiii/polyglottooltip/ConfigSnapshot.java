package com.starskyxiii.polyglottooltip;

import com.starskyxiii.polyglottooltip.core.ReloadImpact;
import java.util.ArrayList;
import java.util.List;

// Only these settings affect data derived from the config.
final class ConfigSnapshot {
    private final List<String> languages = new ArrayList<>(Config.DISPLAY_LANGUAGE.get());
    private final boolean scriptMatching = Config.ENABLE_CHINESE_SCRIPT_MATCHING.get();

    ReloadImpact diff(ConfigSnapshot next) {
        return ReloadImpact.between(languages, scriptMatching, next.languages, next.scriptMatching);
    }
}
