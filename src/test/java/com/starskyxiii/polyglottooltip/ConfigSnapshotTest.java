package com.starskyxiii.polyglottooltip;
//~ forge_config_set

import com.starskyxiii.polyglottooltip.core.ReloadImpact;
import com.starskyxiii.polyglottooltip.core.ReloadRequests;
import org.junit.jupiter.api.Test;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigSnapshotTest {
    @Test
    void displaySettingsDoNotInvalidateDerivedData() {
        TestConfigSupport.load(true);
        Config.DISPLAY_LANGUAGE.set(Collections.singletonList("en_us"));
        ConfigSnapshot before = new ConfigSnapshot();
        Config.TOOLTIP_SECONDARY_NAME_FORMAT.set("&a");
        Config.JADE_SECONDARY_NAME_FORMAT.set("&b");
        Config.ALWAYS_SHOW.set(true);
        assertEquals(ReloadImpact.NONE, before.diff(new ConfigSnapshot()));
        Config.ENABLE_CHINESE_SCRIPT_MATCHING.set(false);
        assertEquals(ReloadImpact.SEARCH_ONLY, before.diff(new ConfigSnapshot()));
        Config.DISPLAY_LANGUAGE.set(Collections.singletonList("ja_jp"));
        assertEquals(ReloadImpact.FULL_LANGUAGE_RELOAD, before.diff(new ConfigSnapshot()));
        Config.DISPLAY_LANGUAGE.set(Collections.singletonList("en_us"));
        Config.ALWAYS_SHOW.set(false);
        TestConfigSupport.load(true);
    }

    @Test
    void olderCompletionCannotReplaceNewerSnapshot() {
        ReloadRequests requests = new ReloadRequests();
        long older = requests.begin();
        long newer = requests.begin();
        StringBuilder published = new StringBuilder();
        requests.apply(newer, () -> published.append("new"));
        requests.apply(older, () -> published.append("old"));
        assertEquals("new", published.toString());
    }
}
