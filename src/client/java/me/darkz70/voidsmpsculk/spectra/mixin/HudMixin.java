package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import me.darkz70.voidsmpsculk.spectra.client.SpectraRtsHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Мировой РТС-HUD как в RON: пока активна РТС и нет экрана, поверх ванильного HUD
 * рисуются миникарта, маркеры выбора/цели и HP-бары (без экрана — как Orthoview).
 */
@Mixin(Hud.class)
public abstract class HudMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void voidspectra$drawRtsHud(GuiGraphicsExtractor context, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive || SpectraClientState.currentScreen != null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) return;
        SpectraRtsHud.draw(context, mc);
    }
}
