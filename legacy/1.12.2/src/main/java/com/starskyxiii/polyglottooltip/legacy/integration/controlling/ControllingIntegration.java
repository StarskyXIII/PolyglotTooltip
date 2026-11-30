package com.starskyxiii.polyglottooltip.legacy.integration.controlling;

import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public final class ControllingIntegration implements Integration {
    private final ControllingSearch search;
    private final IntegrationGuard guard;
    private volatile boolean stale;

    ControllingIntegration(ControllingSearch search, IntegrationGuard guard) {
        this.search = search;
        this.guard = guard;
    }

    @Override
    public String id() {
        return search.modid;
    }

    @Override
    public String modid() {
        return search.modid;
    }

    @Override
    public void start() {
        search.activate(guard);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void invalidateSearch() {
        stale = true;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && stale) {
            stale = false;
            GuiScreen screen = Minecraft.func_71410_x().field_71462_r;
            if (screen instanceof RefreshableControlsScreen) {
                RefreshableControlsScreen controls = (RefreshableControlsScreen) screen;
                if (controls.polyglot$search() == search) {
                    guard.run(controls::refreshKeys);
                }
            }
        }
    }
}
