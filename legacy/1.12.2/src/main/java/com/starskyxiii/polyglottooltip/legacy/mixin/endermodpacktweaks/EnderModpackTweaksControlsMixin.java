package com.starskyxiii.polyglottooltip.legacy.mixin.endermodpacktweaks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.starskyxiii.polyglottooltip.legacy.integration.controlling.ControllingSearch;
import com.starskyxiii.polyglottooltip.legacy.integration.controlling.RefreshableControlsScreen;

@Pseudo
@Mixin(targets = "io.enderdev.endermodpacktweaks.features.keybinds.GuiNewControls", remap = false)
public abstract class EnderModpackTweaksControlsMixin implements RefreshableControlsScreen {
    @Override
    public ControllingSearch polyglot$search() {
        return ControllingSearch.ENDER_MODPACK_TWEAKS;
    }

    @WrapOperation(method = "refreshKeys()V", require = 0, at = @At(value = "INVOKE",
            target = "Lio/enderdev/endermodpacktweaks/features/keybinds/GuiNewControls;translate(Ljava/lang/String;)Ljava/lang/String;"))
    private String polyglot$searchText(@Coerce Object screen, String key, Operation<String> original) {
        return polyglot$search().searchText(key, original.call(screen, key));
    }
}
