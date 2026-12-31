package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4: isLeftPressed()/isMiddlePressed()/isRightPressed() в компиляционном jar отсутствуют —
 * трекаем кнопки сами на входе MouseHandler.onButton (GLFW: 0=L,1=R,2=M; action 1=press).
 * Аксессор кнопки достаём рефлексией: имя в 26.4 не подтверждено, клики редкие — цена нулевая.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerButtonsMixin {

    @Inject(method = "onButton", at = @At("HEAD"))
    private void voidspectra$trackButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        try {
            int button = extractButton(info);
            boolean pressed = action == 1;
            if (button == 0) SpectraClientState.worldL = pressed;
            else if (button == 1) SpectraClientState.worldR = pressed;
            else if (button == 2) SpectraClientState.worldM = pressed;
        } catch (Throwable ignored) {
        }
    }

    private static int extractButton(MouseButtonInfo info) throws Exception {
        Class<?> c = info.getClass();
        for (String name : new String[]{"button", "id", "getButton"}) {
            try {
                var m = c.getMethod(name);
                Object v = m.invoke(info);
                if (v instanceof Number n) return n.intValue();
            } catch (NoSuchMethodException ignored) {
            }
        }
        for (String name : new String[]{"button", "id"}) {
            try {
                var f = c.getDeclaredField(name);
                f.setAccessible(true);
                Object v = f.get(info);
                if (v instanceof Number n) return n.intValue();
            } catch (NoSuchFieldException ignored) {
            }
        }
        return -1;
    }
}
