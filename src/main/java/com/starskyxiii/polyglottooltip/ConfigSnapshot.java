package com.starskyxiii.polyglottooltip;

import com.starskyxiii.polyglottooltip.core.ReloadImpact;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

// Only these settings affect data derived from the config.
final class ConfigSnapshot {
    private final List<String> languages = new ArrayList<>(Config.DISPLAY_LANGUAGE.get());
    private final boolean scriptMatching = Config.ENABLE_CHINESE_SCRIPT_MATCHING.get();

    ReloadImpact diff(ConfigSnapshot next) {
        return ReloadImpact.between(languages, scriptMatching, next.languages, next.scriptMatching);
    }

    static final class Tracker {
        private ConfigSnapshot previous;

        synchronized void refresh(Executor client, Consumer<ReloadImpact> configChanged) {
            ConfigSnapshot next = new ConfigSnapshot();
            ReloadImpact impact = previous == null ? ReloadImpact.FULL_LANGUAGE_RELOAD : previous.diff(next);
            previous = next;
            // Before client construction, the initial resource reload will read the loaded config.
            if (client != null && impact != ReloadImpact.NONE) {
                client.execute(() -> configChanged.accept(impact));
            }
        }
    }
}
