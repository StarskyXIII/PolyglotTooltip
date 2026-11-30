package com.starskyxiii.polyglottooltip.legacy.mixin.theoneprobe;

import java.util.UUID;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.starskyxiii.polyglottooltip.legacy.integration.theoneprobe.TopHud;

import mcjty.theoneprobe.api.IElement;
import mcjty.theoneprobe.api.IOverlayStyle;
import mcjty.theoneprobe.apiimpl.ProbeInfo;
import net.minecraft.util.math.BlockPos;

@Pseudo
@Mixin(targets = "mcjty.theoneprobe.rendering.OverlayRenderer", remap = false)
public abstract class TopOverlayMixin {
    private static final String ARGS = "renderElements(Lmcjty/theoneprobe/apiimpl/ProbeInfo;"
            + "Lmcjty/theoneprobe/api/IOverlayStyle;DDLmcjty/theoneprobe/api/IElement;";
    private static final String NORMAL = ARGS + ")V";
    private static final String FADING = ARGS + "Z)V";

    @Inject(method = "registerProbeInfo(ILnet/minecraft/util/math/BlockPos;Lmcjty/theoneprobe/apiimpl/ProbeInfo;)V",
            at = @At("HEAD"), require = 0)
    private static void polyglot$block(int dimension, BlockPos pos, ProbeInfo info, CallbackInfo ci) {
        TopHud.registerBlock(dimension, pos, info);
    }

    @Inject(method = "registerProbeInfo(Ljava/util/UUID;Lmcjty/theoneprobe/apiimpl/ProbeInfo;)V",
            at = @At("HEAD"), require = 0)
    private static void polyglot$entity(UUID id, ProbeInfo info, CallbackInfo ci) {
        TopHud.registerEntity(id, info);
    }

    @Inject(method = NORMAL, at = @At("HEAD"), require = 0)
    private static void polyglot$begin(ProbeInfo info, IOverlayStyle style, double width, double height,
                                      IElement extra, CallbackInfo ci) {
        TopHud.beginRender(info);
    }

    @Inject(method = FADING, at = @At("HEAD"), require = 0)
    private static void polyglot$beginFading(ProbeInfo info, IOverlayStyle style, double width, double height,
                                            IElement extra, boolean fading, CallbackInfo ci) {
        TopHud.beginRender(info);
    }

    @Inject(method = {NORMAL, FADING}, at = @At("RETURN"), require = 0)
    private static void polyglot$end(CallbackInfo ci) {
        TopHud.endRender();
    }

    // RETURN injections cannot run when a native or third-party element throws.
    @WrapMethod(method = NORMAL, require = 0)
    private static void polyglot$guard(ProbeInfo info, IOverlayStyle style, double width, double height,
                                      IElement extra, Operation<Void> original) {
        TopHud.RenderFrame previous = TopHud.currentFrame();
        try {
            original.call(info, style, width, height, extra);
        } finally {
            TopHud.restore(previous);
        }
    }

    @WrapMethod(method = FADING, require = 0)
    private static void polyglot$guardFading(ProbeInfo info, IOverlayStyle style, double width, double height,
                                            IElement extra, boolean fading, Operation<Void> original) {
        TopHud.RenderFrame previous = TopHud.currentFrame();
        try {
            original.call(info, style, width, height, extra, fading);
        } finally {
            TopHud.restore(previous);
        }
    }
}
