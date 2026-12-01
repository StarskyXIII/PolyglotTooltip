package com.starskyxiii.polyglottooltip.legacy.integration.mekanism;

import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;

import com.starskyxiii.polyglottooltip.legacy.PolyglotTooltipMod;
import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolvers;

public final class MekanismIntegration implements Integration {
    public static final String ID = "mekanism";
    public static final String MODID = "mekanism";

    static volatile IntegrationGuard active;
    static boolean resolverRegistered;

    private final IntegrationGuard guard;
    private final ClassLoader loader;
    private final Consumer<MekanismNameResolver> register;

    public MekanismIntegration(IntegrationGuard guard) {
        this(guard, MekanismIntegration.class.getClassLoader(), SpecialItemNameResolvers::register);
    }

    MekanismIntegration(IntegrationGuard guard, ClassLoader loader, Consumer<MekanismNameResolver> register) {
        this.guard = guard;
        this.loader = loader;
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
        synchronized (MekanismIntegration.class) {
            active = guard;
            if (resolverRegistered) {
                return;
            }
            try {
                register.accept(new MekanismNameResolver(loader));
                resolverRegistered = true;
            } catch (ReflectiveOperationException | LinkageError error) {
                LogManager.getLogger(PolyglotTooltipMod.MOD_ID).warn("Skipped Mekanism item names: API unavailable", error);
            }
        }
    }
}
