package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4: публичного доступа к текущему экрану у Minecraft нет — трекаем его сами
 * (нужно внутриигровому РТС-курсору: режим только когда экрана нет вообще).
 */
@Mixin(Minecraft.class)
public abstract class MinecraftScreenMixin {

    @Inject(method = "setScreenAndShow", at = @At("HEAD"))
    private void voidspectra$trackScreen(Screen screen, CallbackInfo ci) {
        SpectraClientState.currentScreen = screen;
    }
}
