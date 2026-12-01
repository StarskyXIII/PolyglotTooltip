package com.starskyxiii.polyglottooltip.legacy.integration.mekanism;

import org.apache.logging.log4j.LogManager;

import com.starskyxiii.polyglottooltip.legacy.PolyglotTooltipMod;
import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolvers;

public final class MekanismIntegration implements Integration {
    public static final String ID = "mekanism";
    public static final String MODID = "mekanism";

    static volatile IntegrationGuard active;

    private final IntegrationGuard guard;

    public MekanismIntegration(IntegrationGuard guard) {
        this.guard = guard;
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
        active = guard;
        try {
            SpecialItemNameResolvers.register(new MekanismNameResolver(guard, getClass().getClassLoader()));
        } catch (ReflectiveOperationException | LinkageError error) {
            LogManager.getLogger(PolyglotTooltipMod.MOD_ID).warn("Skipped Mekanism item names: API unavailable", error);
        }
    }
}
