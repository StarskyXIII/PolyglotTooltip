package com.starskyxiii.polyglottooltip.legacy.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.PolyglotTooltipMod;
import com.starskyxiii.polyglottooltip.legacy.integration.hwyla.HwylaIntegration;

import net.minecraftforge.fml.common.Mod;

public class HudIntegrationsTest {
    private final List<String> warnings = new ArrayList<>();

    private Integrations start(Predicate<String> loaded, Predicate<String> enabled) {
        List<Integrations.Entry> gated = new ArrayList<>();
        for (Integrations.Entry entry : Integrations.known()) {
            if (entry.modid != null) {
                gated.add(entry);
            }
        }
        Integrations integrations = new Integrations(gated, loaded, enabled,
                (message, error) -> warnings.add(message));
        integrations.start();
        return integrations;
    }

    @Test
    public void registersTopAndHwylaUnderTheirModids() {
        List<String> modids = new ArrayList<>();
        for (Integrations.Entry entry : Integrations.known()) {
            modids.add(entry.id + "=" + entry.modid);
        }
        assertTrue(modids.contains("top=theoneprobe"));
        assertTrue(modids.contains("hwyla=waila"));
    }

    @Test
    public void startsBothWithoutTheirModClassesOnTheClasspath() throws Exception {
        runWithoutHudMods("checkStartup");
    }

    private void runWithoutHudMods(String check) throws Exception {
        URLClassLoader tests = (URLClassLoader) getClass().getClassLoader();
        try (URLClassLoader isolated = new URLClassLoader(tests.getURLs(), null) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("mcp.mobius.waila.") || name.startsWith("mcjty.theoneprobe.")) {
                    throw new ClassNotFoundException(name);
                }
                return super.loadClass(name, resolve);
            }
        }) {
            assertThrows(ClassNotFoundException.class, () -> isolated.loadClass("mcp.mobius.waila.api.event.WailaTooltipEvent"));
            Class<?> suite = isolated.loadClass(getClass().getName());
            suite.getMethod(check).invoke(suite.getDeclaredConstructor().newInstance());
        }
    }

    public void checkStartup() {
        // Call directly so the registry's guard cannot mask a linkage error.
        new HwylaIntegration(new IntegrationGuard("hwyla")).start();
        Integrations integrations = start(modid -> modid.equals("theoneprobe") || modid.equals("waila"), id -> true);
        assertEquals(Arrays.asList("top", "hwyla"), integrations.active());
        assertTrue(integrations.disabled().isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void requiresMixinBooter() {
        assertTrue(Arrays.asList(PolyglotTooltipMod.class.getAnnotation(Mod.class).dependencies().split(";"))
                .contains("required-after:mixinbooter"));
    }

    @Test
    public void skipsIntegrationsWhoseModIsNotLoaded() throws Exception {
        runWithoutHudMods("checkModGate");
    }

    public void checkModGate() {
        Integrations integrations = start(modid -> modid.equals("waila"), id -> true);
        assertEquals(Collections.singletonList("hwyla"), integrations.active());
        assertTrue(integrations.disabled().isEmpty());
    }

    @Test
    public void turningOneOffLeavesTheOtherRunning() throws Exception {
        runWithoutHudMods("checkConfigGate");
    }

    public void checkConfigGate() {
        Integrations topOff = start(modid -> modid.equals("theoneprobe") || modid.equals("waila"), id -> !id.equals("top"));
        assertEquals(Collections.singletonList("hwyla"), topOff.active());
        assertEquals(Collections.singletonList("top (turned off in the config)"), topOff.disabled());

        Integrations hwylaOff = start(modid -> modid.equals("theoneprobe") || modid.equals("waila"), id -> !id.equals("hwyla"));
        assertEquals(Collections.singletonList("top"), hwylaOff.active());
        assertEquals(Collections.singletonList("hwyla (turned off in the config)"), hwylaOff.disabled());
    }
}
