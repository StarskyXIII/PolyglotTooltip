package com.starskyxiii.polyglottooltip.legacy.integration.controlling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.integration.Integrations;

public class ControllingSearchTest {
    @Test
    public void emtAloneSearchesSecondaryBindingAndCategoryNamesInBothScripts() {
        Map<String, List<String>> names = new HashMap<>();
        names.put("key.jump", Collections.singletonList("跳躍"));
        names.put("key.categories.movement", Collections.singletonList("移動"));
        ControllingSearch emt = new ControllingSearch("endermodpacktweaks", (key, shown) -> names.get(key));
        ControllingSearch controlling = new ControllingSearch("controlling", (key, shown) -> names.get(key));
        Integrations integrations = new Integrations(Arrays.asList(controlling.entry(), emt.entry()),
                "endermodpacktweaks"::equals, id -> true, (message, error) -> { throw new AssertionError(message, error); });
        integrations.start();
        assertEquals(Collections.singletonList("endermodpacktweaks"), integrations.active());
        assertEquals("Jump\n跳躍\n跳跃", emt.searchText("key.jump", "Jump"));
        assertEquals("Movement\n移動\n移动", emt.searchText("key.categories.movement", "Movement"));
        assertEquals("Jump", controlling.searchText("key.jump", "Jump"));
    }

    @Test
    public void disablingEmtKeepsItsOriginalText() {
        ControllingSearch emt = new ControllingSearch("endermodpacktweaks", (key, shown) -> Collections.singletonList("跳躍"));
        Integrations integrations = new Integrations(Collections.singletonList(emt.entry()), id -> true, id -> false,
                (message, error) -> { throw new AssertionError(message, error); });
        integrations.start();
        assertEquals("Jump", emt.searchText("key.jump", "Jump"));
    }

    @Test
    public void searchTextAddsTheSecondaryNameAfterTheShownName() {
        assertEquals("跳跃\njump", ControllingSearch.text("跳跃", Collections.singletonList("Jump"), false));
        assertEquals("移动\nmovement\n移動",
                ControllingSearch.text("移动", Arrays.asList("Movement", "移動"), false));
    }

    @Test
    public void searchTextIsTheShownNameWithoutSecondaryNames() {
        assertEquals("跳跃", ControllingSearch.text("跳跃", Collections.emptyList(), false));
    }

    @Test
    public void theLowercasedSearchTextContainsTheSecondaryQuery() {
        String text = ControllingSearch.text("跳跃", Collections.singletonList("Jump"), false).toLowerCase();
        assertTrue(text.contains("jump"));
        assertTrue(text.contains("跳跃"));
    }

    @Test
    public void withoutAKeyTheShownNameIsKept() {
        assertEquals("跳跃", ControllingSearch.CONTROLLING.searchText(null, "跳跃"));
    }
}
