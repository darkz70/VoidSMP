package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraBaseScreen;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;

/**
 * Клиентское состояние: последний снимок армии + смещение РТС-камеры от тела игрока.
 */
public final class SpectraClientState {

    public static volatile SpectraSnapshot latest = null;

    /** Активный экран меню (26.4: Minecraft.screen убран — трекаем сами). */
    public static volatile SpectraBaseScreen activeBaseScreen = null;

    public static volatile boolean rtsActive = false;
    public static volatile double offsetX = 0.0;
    public static volatile double offsetY = 0.0;
    public static volatile double offsetZ = 0.0;

    private SpectraClientState() {}

    public static void applySnapshot(SpectraSnapshot snapshot) {
        latest = snapshot;
        if (snapshot != null) {
            if (snapshot.rtsActive && !rtsActive) resetOffset();
            rtsActive = snapshot.rtsActive;
            if (!rtsActive) resetOffset();
        }
    }

    public static void resetOffset() {
        offsetX = 0.0;
        offsetY = 0.0;
        offsetZ = 0.0;
    }

    /** Ограничения из ТЗ: ±50 по горизонтали от тела, ±7 по вертикали. */
    public static void clampOffset() {
        double len = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        if (len > 50.0 && len > 0.0001) {
            offsetX *= 50.0 / len;
            offsetZ *= 50.0 / len;
        }
        if (offsetY > 7.0) offsetY = 7.0;
        if (offsetY < -7.0) offsetY = -7.0;
    }
}
