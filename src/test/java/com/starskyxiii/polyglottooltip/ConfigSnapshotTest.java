package com.starskyxiii.polyglottooltip;
//~ forge_config_set

import com.starskyxiii.polyglottooltip.core.ReloadImpact;
import com.starskyxiii.polyglottooltip.core.ReloadRequests;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigSnapshotTest {
    @Test
    void earlyConfigEventsRecordSettingsUntilTheClientCanRefresh() {
        TestConfigSupport.load(true);
        ConfigSnapshot.Tracker tracker = new ConfigSnapshot.Tracker();
        List<Runnable> queued = new ArrayList<>();
        List<ReloadImpact> applied = new ArrayList<>();
        try {
            Config.DISPLAY_LANGUAGE.set(Collections.singletonList("ja_jp"));
            tracker.refresh(null, applied::add);
            Config.ENABLE_CHINESE_SCRIPT_MATCHING.set(false);
            tracker.refresh(null, applied::add);
            tracker.refresh(queued::add, applied::add);
            Config.TOOLTIP_SECONDARY_NAME_FORMAT.set("&a");
            tracker.refresh(queued::add, applied::add);
            assertEquals(0, queued.size());

            Config.ENABLE_CHINESE_SCRIPT_MATCHING.set(true);
            tracker.refresh(queued::add, applied::add);
            Config.DISPLAY_LANGUAGE.set(Collections.singletonList("de_de"));
            tracker.refresh(queued::add, applied::add);
            assertEquals(0, applied.size());
            queued.forEach(Runnable::run);
            assertEquals(Arrays.asList(ReloadImpact.SEARCH_ONLY, ReloadImpact.FULL_LANGUAGE_RELOAD), applied);
        } finally {
            Config.DISPLAY_LANGUAGE.set(Collections.singletonList("en_us"));
            TestConfigSupport.load(true);
        }
    }

    @Test
    void firstConfigEventWithReadyClientRequestsLanguageReload() {
        TestConfigSupport.load(true);
        List<ReloadImpact> applied = new ArrayList<>();
        new ConfigSnapshot.Tracker().refresh(Runnable::run, applied::add);
        assertEquals(Collections.singletonList(ReloadImpact.FULL_LANGUAGE_RELOAD), applied);
    }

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
