package com.starskyxiii.polyglottooltip.legacy.integration.hwyla;

import static org.junit.Assert.*;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;

import mcp.mobius.waila.api.IWailaCommonAccessor;
import mcp.mobius.waila.api.event.WailaTooltipEvent;
import mcp.mobius.waila.api.impl.TipList;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class HwylaHudTest {
    private IntegrationGuard previous;
    private final TipList<String, String> tip = new TipList<>();
    private final IWailaCommonAccessor accessor = (IWailaCommonAccessor) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{IWailaCommonAccessor.class},
            (proxy, method, args) -> { throw new AssertionError(method); });
    private final WailaTooltipEvent event = new WailaTooltipEvent(tip, accessor);

    @Before
    public void enable() {
        previous = HwylaIntegration.active;
        HwylaIntegration.active = new IntegrationGuard("hwyla");
    }

    @After
    public void restore() {
        HwylaIntegration.active = previous;
    }

    @Test
    public void repeatedStartsDeliverEachEventOnceAcrossInstances() {
        HwylaIntegration.active = null;
        List<HwylaHud> registered = new ArrayList<>();
        Consumer<Object> register = listener -> registered.add((HwylaHud) listener);
        HwylaIntegration first = new HwylaIntegration(new IntegrationGuard("hwyla"), register);
        first.start();
        first.start();
        IntegrationGuard latest = new IntegrationGuard("hwyla");
        new HwylaIntegration(latest, register).start();

        AtomicInteger deliveries = new AtomicInteger();
        WailaTooltipEvent posted = new WailaTooltipEvent(tip, accessor) {
            @Override
            public List<String> getCurrentTip() {
                deliveries.incrementAndGet();
                return super.getCurrentTip();
            }
        };
        registered.forEach(listener -> listener.onTooltip(posted));
        assertEquals(1, deliveries.get());
        assertSame(latest, HwylaIntegration.active);
    }

    @Test
    public void insertsAfterTitleInOriginalTipOnlyOnce() {
        tip.addAll(Arrays.asList("Titel", "Minecraft"));
        HwylaHud listener = new HwylaHud(target -> {
            assertSame(accessor, target);
            return Collections.singletonList("Title");
        });
        listener.onTooltip(event);
        listener.onTooltip(event);
        assertEquals(Arrays.asList("Titel", Config.settings().hudPrefix() + "Title", "Minecraft"), tip);
        assertEquals(0, HwylaIntegration.active.failures());
    }

    @Test
    public void skipsClearedTipBeforeResolvingNames() {
        HwylaHud listener = new HwylaHud(target -> { throw new AssertionError("Unexpected lookup"); });
        listener.onTooltip(event);
        assertTrue(tip.isEmpty());
        assertEquals(0, HwylaIntegration.active.failures());
    }

    @Test
    public void listensAfterNormalTooltipHandlers() throws Exception {
        assertEquals(EventPriority.LOWEST, HwylaHud.class.getMethod("onTooltip", WailaTooltipEvent.class)
                .getAnnotation(SubscribeEvent.class).priority());
    }
}
