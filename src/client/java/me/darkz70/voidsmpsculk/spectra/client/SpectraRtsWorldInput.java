package me.darkz70.voidsmpsculk.spectra.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/**
 * Внутриигровой РТС-курсор как в Reign of Nether (OrthoviewClientEvents): экрана НЕТ —
 * мышь освобождена (releaseMouse), курсор и кнопки поллятся из MouseHandler каждый тик:
 * панорама к краям, выбор кликом/рамкой, ПКМ-приказы, драги MMB/Alt, группы 1-9, стоп X.
 * Ванильные клики при освобождённом курсоре молчат — мир обрабатывает только наш ввод, как RON.
 */
public final class SpectraRtsWorldInput {

    private SpectraRtsWorldInput() {}

    private static boolean wasWorld = false;
    private static boolean prevL, prevM, prevR;
    static int dragMode = 0; // 1 рамка выбора, 2 панорама, 3 поворот (пакетные — рисует HUD)
    static double startX, startY, curX, curY, lastX, lastY;
    private static boolean dragShift;
    private static final boolean[] prevDigit = new boolean[10];
    private static boolean prevStop = false;

    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null || mc.mouseHandler == null) return;
        MouseHandler mh = mc.mouseHandler;
        boolean exitGrace = System.currentTimeMillis() - SpectraClientState.lastRtsExitSentMs < 500;
        boolean worldMode = SpectraClientState.rtsActive && SpectraClientState.currentScreen == null && !exitGrace;
        if (!worldMode) {
            if (wasWorld && SpectraClientState.currentScreen == null && !mh.isMouseGrabbed()) {
                mh.grabMouse(); // РТС закончился — вернуть захват мыши игре
            }
            wasWorld = false;
            prevL = prevM = prevR = false;
            dragMode = 0;
            return;
        }
        wasWorld = true;
        if (mh.isMouseGrabbed()) mh.releaseMouse();

        var window = mc.getWindow();
        int guiW = window.getGuiScaledWidth();
        int guiH = window.getGuiScaledHeight();
        double mx = mh.getScaledXPos(window);
        double my = mh.getScaledYPos(window);
        boolean alt = keyDown("key.keyboard.left.alt") || keyDown("key.keyboard.right.alt");
        boolean shift = keyDown("key.keyboard.left.shift") || keyDown("key.keyboard.right.shift");
        boolean l = SpectraClientState.worldL, m = SpectraClientState.worldM, r = SpectraClientState.worldR;

        edgePan(mc, mx, my, guiW, guiH);
        handleGroupsAndStop(mc);

        if (m && !prevM) startDrag(2, mx, my);
        if (l && !prevL) {
            if (alt) {
                startDrag(2, mx, my);
            } else if (isOverMinimap(mx, my, guiH)) {
                jumpMinimap(mx, my, guiH);
            } else {
                Entity hit = SpectraRtsAim.raycastEntityAt(mc, guiW, guiH, mx, my);
                if (isOwnSoldier(mc, hit)) {
                    int id = ((SpectraSoldierEntity) hit).getSoldierId();
                    if (!shift) SpectraClientState.microSelection.clear();
                    if (SpectraClientState.microSelection.contains(id)) SpectraClientState.microSelection.remove(id);
                    else SpectraClientState.microSelection.add(id);
                    playClick(mc, 1.3f);
                } else if (hit != null && hit.isAlive() && isEnemy(mc, hit)) {
                    send(new SpectraPayloads.MenuActionPayload("set_target", hit.getId()));
                    playClick(mc, 1.1f);
                } else {
                    dragShift = shift;
                    startDrag(1, mx, my);
                }
            }
        }
        if (r && !prevR) {
            if (alt) {
                startDrag(3, mx, my);
            } else {
                rightClickOrder(mc, guiW, guiH, mx, my);
            }
        }

        if (dragMode == 1) { curX = mx; curY = my; }
        if (dragMode == 2) panByDelta(mc, mx - lastX, my - lastY, guiH);
        if (dragMode == 3) SpectraClientState.yawOffset += (float) ((mx - lastX) * 0.3);
        lastX = mx; lastY = my;

        if (!l && prevL) {
            if (dragMode == 1) finishBox(mc, guiW, guiH);
            if (dragMode == 2) dragMode = 0;
        }
        if (!m && prevM && dragMode == 2) dragMode = 0;
        if (!r && prevR && dragMode == 3) {
            dragMode = 0;
            if (Math.hypot(mx - startX, my - startY) < 6) attackMoveAt(mc, guiW, guiH, mx, my);
        }
        prevL = l; prevM = m; prevR = r;
    }

    private static void startDrag(int mode, double mx, double my) {
        dragMode = mode;
        startX = curX = lastX = mx;
        startY = curY = lastY = my;
    }

    private static boolean keyDown(String key) {
        try {
            return InputConstants.isKeyDown(InputConstants.getKey(key).getValue());
        } catch (Throwable t) {
            return false;
        }
    }

    private static void send(SpectraPayloads.MenuActionPayload p) {
        ClientPlayNetworking.send(p);
    }

    private static String selectedIds() {
        StringBuilder sb = new StringBuilder();
        for (Integer id : SpectraClientState.microSelection) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        return sb.toString();
    }

    private static boolean isOwnSoldier(Minecraft mc, Entity ent) {
        return ent instanceof SpectraSoldierEntity se && se.getSoldierId() > 0
                && mc.player.getUUID().equals(se.getOwnerUuid());
    }

    private static boolean isEnemy(Minecraft mc, Entity ent) {
        if (ent == mc.player) return false;
        if (ent instanceof SpectraSoldierEntity se) {
            return se.getOwnerUuid() != null && !se.getOwnerUuid().equals(mc.player.getUUID());
        }
        if (ent instanceof net.minecraft.world.entity.player.Player) return true;
        return ent instanceof net.minecraft.world.entity.monster.Enemy;
    }

    private static void rightClickOrder(Minecraft mc, int guiW, int guiH, double mx, double my) {
        Entity hit = SpectraRtsAim.raycastEntityAt(mc, guiW, guiH, mx, my);
        if (isOwnSoldier(mc, hit)) {
            send(new SpectraPayloads.MenuActionPayload("rts_escort", hit.getId()));
            playClick(mc, 1.0f);
            return;
        }
        String ids = selectedIds();
        if (hit != null && hit.isAlive() && isEnemy(mc, hit)) {
            if (!ids.isEmpty()) send(new SpectraPayloads.MenuActionPayload("rts_micro_attack", hit.getId(), ids));
            else send(new SpectraPayloads.MenuActionPayload("set_target", hit.getId()));
            playClick(mc, 1.0f);
            return;
        }
        if (ids.isEmpty()) return;
        BlockPos bp = SpectraRtsAim.raycastBlockPosAt(mc, guiW, guiH, mx, my);
        if (bp != null) {
            send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), ids));
            playClick(mc, 0.9f);
        }
    }

    private static void attackMoveAt(Minecraft mc, int guiW, int guiH, double mx, double my) {
        String ids = selectedIds();
        if (ids.isEmpty()) return;
        BlockPos bp = SpectraRtsAim.raycastBlockPosAt(mc, guiW, guiH, mx, my);
        if (bp == null) return;
        send(new SpectraPayloads.MenuActionPayload("rts_micro_attackmove", bp.getX(), bp.getY(), bp.getZ(), ids));
        playClick(mc, 1.0f);
    }

    private static boolean isOverMinimap(double mx, double my, int guiH) {
        int y0 = guiH - 110 - 12;
        return mx >= 12 && mx < 122 && my >= y0 && my < y0 + 110;
    }

    private static void jumpMinimap(double mx, double my, int guiH) {
        double dx = (mx - (12 + 55.0)) * (256.0 / 110.0);
        double dz = (my - (guiH - 122 + 55.0)) * (256.0 / 110.0);
        SpectraClientState.offsetX += dx;
        SpectraClientState.offsetZ += dz;
        SpectraClientState.clampOffset();
    }

    private static void finishBox(Minecraft mc, int guiW, int guiH) {
        double x0 = Math.min(startX, curX), x1 = Math.max(startX, curX);
        double y0 = Math.min(startY, curY), y1 = Math.max(startY, curY);
        boolean tiny = (x1 - x0) < 6 && (y1 - y0) < 6;
        dragMode = 0;
        if (tiny) {
            if (!dragShift) SpectraClientState.microSelection.clear();
            return;
        }
        if (!dragShift) SpectraClientState.microSelection.clear();
        double[] out = new double[2];
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof SpectraSoldierEntity se) || se.getSoldierId() <= 0) continue;
            if (!mc.player.getUUID().equals(se.getOwnerUuid())) continue;
            if (!SpectraRtsAim.projectToScreen(mc, guiW, guiH, se.position(), out)) continue;
            if (out[0] >= x0 && out[0] <= x1 && out[1] >= y0 && out[1] <= y1) {
                SpectraClientState.microSelection.add(se.getSoldierId());
            }
        }
        playClick(mc, 1.2f);
    }

    private static void panByDelta(Minecraft mc, double dx, double dy, int guiH) {
        double scale = SpectraClientState.orthoHeight() / Math.max(1, guiH);
        double yawRad = Math.toRadians(mc.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad), rz = -Math.sin(yawRad);
        SpectraClientState.offsetX -= (rx * dx - fx * dy) * scale;
        SpectraClientState.offsetZ -= (rz * dx - fz * dy) * scale;
        SpectraClientState.clampOffset();
    }

    private static void edgePan(Minecraft mc, double mx, double my, int guiW, int guiH) {
        double yawRad = Math.toRadians(mc.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad), rz = -Math.sin(yawRad);
        double step = Math.max(0.4, SpectraClientState.orthoHeight() * 0.02);
        if (mx < 28) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; }
        if (mx > guiW - 28) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; }
        if (my < 28) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; }
        if (my > guiH - 28) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; }
        SpectraClientState.clampOffset();
    }

    private static void handleGroupsAndStop(Minecraft mc) {
        boolean ctrl = SpectraClient.rtsCtrl != null && SpectraClient.rtsCtrl.isDown();
        for (int i = 1; i <= 9; i++) {
            var km = (SpectraClient.rtsGroupKeys != null && i - 1 < SpectraClient.rtsGroupKeys.size())
                    ? SpectraClient.rtsGroupKeys.get(i - 1) : null;
            boolean down = km != null && km.isDown();
            if (down && !prevDigit[i]) {
                if (ctrl) {
                    SpectraClientState.controlGroups.put(i, new java.util.LinkedHashSet<>(SpectraClientState.microSelection));
                } else {
                    var g = SpectraClientState.controlGroups.get(i);
                    if (g != null) {
                        SpectraClientState.microSelection.clear();
                        SpectraClientState.microSelection.addAll(g);
                    }
                }
            }
            prevDigit[i] = down;
        }
        boolean stopDown = SpectraClient.rtsStop != null && SpectraClient.rtsStop.isDown();
        if (stopDown && !prevStop) {
            String ids = selectedIds();
            if (!ids.isEmpty()) send(new SpectraPayloads.MenuActionPayload("rts_stop", ids));
        }
        prevStop = stopDown;
    }

    public static void playClick(Minecraft mc, float pitch) {
        try {
            if (mc != null) {
                mc.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(),
                        net.minecraft.sounds.SoundSource.MASTER, 1.0f, pitch,
                        net.minecraft.util.RandomSource.create(), BlockPos.ZERO));
            }
        } catch (Throwable ignored) {
        }
    }
}
