package com.starskyxiii.polyglottooltip.legacy.integration.controlling;

import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.integration.Integrations;
import com.starskyxiii.polyglottooltip.legacy.integration.StorageSearchText;
import com.starskyxiii.polyglottooltip.legacy.minecraft.KeyedNames;

public final class ControllingSearch {
    public static final ControllingSearch CONTROLLING = new ControllingSearch("controlling");
    public static final ControllingSearch ENDER_MODPACK_TWEAKS = new ControllingSearch("endermodpacktweaks");

    final String modid;
    private final BiFunction<String, String, List<String>> secondaryNames;
    private volatile IntegrationGuard guard;

    private ControllingSearch(String modid) {
        this(modid, (key, shown) -> KeyedNames.of(shown, Collections.singletonList(key)).names());
    }

    ControllingSearch(String modid, BiFunction<String, String, List<String>> secondaryNames) {
        this.modid = modid;
        this.secondaryNames = secondaryNames;
    }

    public Integrations.Entry entry() {
        return new Integrations.Entry(modid, modid, guard -> new ControllingIntegration(this, guard));
    }

    void activate(IntegrationGuard guard) {
        this.guard = guard;
    }

    public String searchText(String key, String shown) {
        if (guard == null || key == null || shown == null) {
            return shown;
        }
        return guard.call(() -> text(shown, secondaryNames.apply(key, shown),
                Config.settings().chineseScriptMatching()), shown);
    }

    static String text(String shown, List<String> names, boolean chineseScriptMatching) {
        return names.isEmpty() ? shown : StorageSearchText.compose(shown, names, chineseScriptMatching);
    }
}
