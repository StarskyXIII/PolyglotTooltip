package com.starskyxiii.polyglottooltip.legacy.mixin.ae2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.starskyxiii.polyglottooltip.legacy.integration.ae2.Ae2Tooltips;
import com.starskyxiii.polyglottooltip.legacy.integration.ae2.LabelSearchInvocation;

@Pseudo
@Mixin(targets = {
        "appeng.client.gui.implementations.GuiInterfaceTerminal",
        "appeng.client.gui.implementations.GuiInterfaceConfigurationTerminal",
        "appeng.client.gui.implementations.GuiFluidInterfaceConfigurationTerminal"
}, remap = false)
public abstract class Ae2InterfaceLabelMixin {
    @WrapOperation(method = "refreshList()V", require = 0, at = {
            @At(value = LabelSearchInvocation.ID, target = "Lappeng/client/me/ClientDCInternalInv;getName()Ljava/lang/String;"),
            @At(value = LabelSearchInvocation.ID, target = "Lappeng/client/me/ClientDCInternalFluidInv;getName()Ljava/lang/String;")
    })
    private String polyglot$searchLabel(@Coerce Object entry, Operation<String> original) {
        return Ae2Tooltips.labelSearchText(entry, original.call(entry));
    }
}
