package com.starskyxiii.polyglottooltip.legacy.mixin.theoneprobe;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import mcjty.theoneprobe.api.IElement;

@Pseudo
@Mixin(targets = "mcjty.theoneprobe.apiimpl.elements.AbstractElementPanel", remap = false)
public interface AbstractElementPanelAccessor {
    @Accessor("children")
    List<IElement> polyglot$getChildren();
}
