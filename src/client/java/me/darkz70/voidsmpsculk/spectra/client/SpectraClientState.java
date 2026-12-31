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
    /** Поворот РТС-камеры клавишами Q/E (градусы от направления тела). */
    public static volatile float yawOffset = 0.0f;
    /** Якорь РТС-камеры (позиция тела при входе в РТС): камера считается от якоря + пан,
     *  а не от живого тела — серверные телепорты тела ради чанков больше не трясут картинку. */
    public static volatile double anchorX = 0.0, anchorY = 0.0, anchorZ = 0.0;
    public static volatile boolean anchorValid = false;
    public static volatile long anchorEpoch = 0;
    /** Антидубль выхода из РТС: Esc в экране (onClose) + Esc в клиентском тике. */
    public static volatile long lastRtsExitSentMs = 0;
    /** Текущий экран (26.4: поля screen в Minecraft нет — трекаем миксином setScreenAndShow). */
    public static volatile net.minecraft.client.gui.screens.Screen currentScreen = null;
    /** Общий выбор бойцов РТС: экран и внутриигровой курсор делят один набор (RON-стиль). */
    public static final java.util.Set<Integer> microSelection = new java.util.LinkedHashSet<>();
    /** Состояние кнопок мыши (26.4: isLeftPressed в MouseHandler нет — трекает миксин onButton). */
    public static volatile boolean worldL = false, worldM = false, worldR = false;
    /** Общий реестр контрольных групп 1-9 (экран + мир). */
    public static final java.util.Map<Integer, java.util.Set<Integer>> controlGroups = new java.util.HashMap<>();

    private SpectraClientState() {}

    public static void applySnapshot(SpectraSnapshot snapshot) {
        latest = snapshot;
        if (snapshot != null) {
            if (snapshot.rtsActive && !rtsActive) {
                resetOffset();
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                if (mc != null && mc.player != null) captureAnchor(mc.player.position());
            }
            rtsActive = snapshot.rtsActive;
            if (!rtsActive) { resetOffset(); anchorValid = false; }
        }
    }

    public static void captureAnchor(net.minecraft.world.phys.Vec3 pos) {
        anchorX = pos.x;
        anchorY = pos.y;
        anchorZ = pos.z;
        anchorValid = true;
        anchorEpoch++;
    }

    /** База РТС-камеры: якорь + клиентский пан (Y задаёт террейн под точкой обзора). */
    public static net.minecraft.world.phys.Vec3 anchorBase(double baseY) {
        return new net.minecraft.world.phys.Vec3(anchorX + offsetX, baseY, anchorZ + offsetZ);
    }

    public static void resetOffset() {
        offsetX = 0.0;
        offsetY = 0.0;
        offsetZ = 0.0;
        yawOffset = 0.0f;
    }

    /** Фиксированный наклон РТС-вида вниз (как ортографическая камера в Reign of Nether). */
    public static final float RTS_PITCH = 45.0f;

    /** Лимиты: обзор ±150 блоков от тела, зум offsetY от -7 до +80 (пробел/shift). */
    public static void clampOffset() {
        double len = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        if (len > 150.0 && len > 0.0001) {
            offsetX *= 150.0 / len;
            offsetZ *= 150.0 / len;
        }
        if (offsetY > 80.0) offsetY = 80.0;
        if (offsetY < -7.0) offsetY = -7.0;
    }

    /** Откат камеры назад по виду: при ортографии размер не зависит от дистанции,
     *  дистанция только против клиппинга в террейне. */
    public static double zoomDistance() {
        return 48.0;
    }

    /** Высота ортографической проекции в блоках (как zoom в RON: 10..90, обзор). */
    public static float orthoHeight() {
        return (float) Math.max(4.0, 16.0 + offsetY);
    }

    /** Направление взгляда РТС-камеры: yaw игрока, pitch фиксированный. */
    public static net.minecraft.world.phys.Vec3 rtsViewDir(float yawDeg) {
        float yawRad = (float) Math.toRadians(yawDeg);
        float pitchRad = (float) Math.toRadians(RTS_PITCH);
        float cp = (float) Math.cos(pitchRad);
        return new net.minecraft.world.phys.Vec3(-Math.sin(yawRad) * cp, -Math.sin(pitchRad), Math.cos(yawRad) * cp);
    }

    /** Позиция РТС-камеры: глаза фокуса (тело уже стоит в точке пана — сервер двигает его туда),
     *  откат назад по виду на дистанцию зума. */
    public static net.minecraft.world.phys.Vec3 rtsCameraPos(net.minecraft.world.phys.Vec3 base, float yawDeg) {
        net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(base.x, base.y + 1.62, base.z);
        return eye.subtract(rtsViewDir(yawDeg).scale(zoomDistance()));
    }
}
