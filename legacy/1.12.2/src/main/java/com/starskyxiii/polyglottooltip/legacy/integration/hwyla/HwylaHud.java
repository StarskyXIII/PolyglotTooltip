package com.starskyxiii.polyglottooltip.legacy.integration.hwyla;

import java.util.List;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.integration.hud.HudLines;
import com.starskyxiii.polyglottooltip.legacy.integration.hud.HudNames;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryNames;

import mcp.mobius.waila.api.IWailaCommonAccessor;
import mcp.mobius.waila.api.event.WailaTooltipEvent;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class HwylaHud {
    private final Function<IWailaCommonAccessor, List<String>> resolve;

    HwylaHud() {
        this(accessor -> names(accessor).names());
    }

    HwylaHud(Function<IWailaCommonAccessor, List<String>> resolve) {
        this.resolve = resolve;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTooltip(WailaTooltipEvent event) {
        IntegrationGuard guard = HwylaIntegration.active;
        if (guard != null) {
            guard.run(() -> insertNames(event));
        }
    }

    private void insertNames(WailaTooltipEvent event) {
        List<String> tip = event.getCurrentTip();
        IWailaCommonAccessor accessor = event.getAccessor();
        if (tip == null || tip.isEmpty() || accessor == null) {
            return;
        }
        List<String> lines = HudLines.compose(resolve.apply(accessor), Config.settings().hudPrefix(), tip);
        // A configured prefix can include literal text as well as color codes.
        lines.removeAll(tip);
        if (!lines.isEmpty()) {
            tip.addAll(1, lines);
        }
    }

    private static SecondaryNames names(IWailaCommonAccessor accessor) {
        Entity entity = accessor.getEntity();
        if (entity != null) {
            return HudNames.entity(entity);
        }
        return HudNames.block(accessor.getBlock(), accessor::getStack);
    }
}
