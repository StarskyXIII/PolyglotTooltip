package com.starskyxiii.polyglottooltip.legacy.integration.hwyla;

import java.util.function.Consumer;

import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;

import net.minecraftforge.common.MinecraftForge;

public final class HwylaIntegration implements Integration {
    public static final String ID = "hwyla";
    public static final String MODID = "waila";

    static volatile IntegrationGuard active;

    private final IntegrationGuard guard;
    private final Consumer<Object> register;

    public HwylaIntegration(IntegrationGuard guard) {
        this(guard, listener -> MinecraftForge.EVENT_BUS.register(listener));
    }

    HwylaIntegration(IntegrationGuard guard, Consumer<Object> register) {
        this.guard = guard;
        this.register = register;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modid() {
        return MODID;
    }

    @Override
    public void start() {
        synchronized (HwylaIntegration.class) {
            // The bus owns the listener once the first guard is published.
            if (active == null) {
                try {
                    Class.forName("mcp.mobius.waila.api.event.WailaTooltipEvent", false, getClass().getClassLoader());
                } catch (ClassNotFoundException absent) {
                    return;
                }
                register.accept(new HwylaHud());
            }
            active = guard;
        }
    }
}
