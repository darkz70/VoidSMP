package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import me.darkz70.voidsmpsculk.spectra.client.SpectraClient;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Экран РТС: атака / сопровождение / скручивание, цель под прицелом, точка отхода.
 * Само смещение вида делается клавишами WASD при закрытом экране (см. SpectraClient).
 */
public class SpectraRtsScreen extends SpectraBaseScreen {

    private int microIndex = 0;
    /** Выбранные кликом бойцы (RON-стиль): приказы уходят всем выбранным. */
    private final Set<Integer> microSelection = new LinkedHashSet<>();
    // протяжки мышью (RON): 0=нет, 1=рамка выбора, 2=панорама, 3=поворот камеры
    private int dragMode = 0;
    private boolean dragShift = false;
    private double dragStartX, dragStartY, dragCurX, dragCurY;
    // красный крестик на месте ошибочного приказа (RON)
    private double invalidX, invalidY;
    private long invalidUntil = 0;

    public SpectraRtsScreen(SpectraSnapshot snapshot) {
        super("spectra.rts.title", snapshot);
    }

    @Override
    protected void init() {
        int w = 220;
        int x = centerX() - w / 2;
        int y = height / 2 - 70 - scrollOff;
        int mode = snapshot == null ? -1 : snapshot.rtsMode;
        boolean active = snapshot != null && snapshot.rtsActive;

        addButton((mode == 0 && active ? "§a▶ " : "§c") + "Атака", x, y, w, 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 0)));
        y += 24;
        addButton((mode == 1 && active ? "§a▶ " : "§a") + "Сопровождение", x, y, w, 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 1)));
        y += 24;
        addButton((mode == 2 && active ? "§a▶ " : "§9") + "Скручивание", x, y, w, 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 2)));
        y += 24;
        addButton("§cЦель под прицелом — атаковать", x, y, w, 20, () -> {
            int targetId = -1;
            if (minecraft != null && minecraft.player != null) {
                Entity hit = raycastEntity();
                if (hit != null) targetId = hit.getId();
            }
            send(new SpectraPayloads.MenuActionPayload("set_target", targetId));
            if (minecraft != null) minecraft.setScreenAndShow(null); // приказ отдан — экран закрываем
        });
        y += 24;
        addButton("§9Отход = точка под ногами", x, y, w, 20, () -> {
            if (minecraft == null || minecraft.player == null) return;
            int bx = minecraft.player.blockPosition().getX();
            int by = minecraft.player.blockPosition().getY();
            int bz = minecraft.player.blockPosition().getZ();
            send(new SpectraPayloads.MenuActionPayload("retreat_here", bx, by, bz));
        });
        y += 24;
        // Микро-контроль: выбор одного бойца и личный приказ ему.
        java.util.List<SpectraSnapshot.SoldierView> all = snapshot == null ? java.util.List.of() : snapshot.soldiers;
        if (microIndex >= all.size()) microIndex = Math.max(0, all.size() - 1);
        SpectraSnapshot.SoldierView micro = all.isEmpty() ? null : all.get(microIndex);
        String microLabel = micro == null ? "§7Микро: никого нет"
            : "§eМикро: " + (micro.name != null && !micro.name.isBlank() ? "«" + micro.name + "»"
                : (micro.general ? "§5Генерал" : "Боец #" + micro.id))
            + (microSelection.isEmpty() ? "" : " §7[выбрано: " + microSelection.size() + "]");
        addButton("◀", x, y, 40, 20, () -> {
            if (!all.isEmpty()) { microIndex = (microIndex + all.size() - 1) % all.size(); clearWidgets(); init(); }
        });
        addButton(microLabel, x + 44, y, w - 88, 20, () -> { });
        addButton("▶", x + w - 40, y, 40, 20, () -> {
            if (!all.isEmpty()) { microIndex = (microIndex + 1) % all.size(); clearWidgets(); init(); }
        });
        y += 24;
        addButton("§eМикро: идти к прицелу", x, y, w, 20, () -> {
            if (micro == null || minecraft == null || minecraft.player == null) return;
            BlockPos bp = raycastBlockPos();
            if (bp != null) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), selectedIdsText()));
                if (minecraft != null) minecraft.setScreenAndShow(null);
            }
        });
        y += 24;
        addButton("§cМикро: атаковать цель", x, y, w, 20, () -> {
            if (micro == null || minecraft == null || minecraft.player == null) return;
            Entity hit = raycastEntity();
            if (hit != null) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_attack", hit.getId(), selectedIdsText()));
                if (minecraft != null) minecraft.setScreenAndShow(null);
            }
        });
        y += 24;
        addButton("§aВ бой — закрыть меню", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(null);
        });
        y += 24;
        addButton("§7Выйти из РТС", x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("rts_exit")));
        y += 24;
        addButton("§7Назад", x, y, w, 20, this::backToMain);
        contentBottom = y + 20 + scrollOff;
    }

    // Управление мышью как в Reign of Nether (без построек и их мобов): ЛКМ по своему бойцу —
    // выбрать (Shift — добавить в выбор), ПКМ — приказ выбранным по прицелу, колесо — зум камеры.

    // Группы 1-9 и стоп — как в RON: Ctrl+цифра назначает выбор в группу, цифра выбирает, X — стоп.
    private final java.util.Map<Integer, java.util.Set<Integer>> controlGroups = new java.util.HashMap<>();
    private final boolean[] prevDigit = new boolean[10];
    private boolean prevStop = false;

    @Override
    public void tick() {
        super.tick();
        if (minecraft == null || minecraft.player == null) return;
        boolean ctrl = SpectraClient.rtsCtrl != null && SpectraClient.rtsCtrl.isDown();
        for (int i = 1; i <= 9; i++) {
            KeyMapping km = (SpectraClient.rtsGroupKeys != null && i - 1 < SpectraClient.rtsGroupKeys.size())
                    ? SpectraClient.rtsGroupKeys.get(i - 1) : null;
            boolean down = km != null && km.isDown();
            if (down && !prevDigit[i]) {
                if (ctrl) {
                    controlGroups.put(i, new LinkedHashSet<>(microSelection));
                } else {
                    Set<Integer> g = controlGroups.get(i);
                    if (g != null) {
                        microSelection.clear();
                        microSelection.addAll(g);
                        clearWidgets();
                        init();
                    }
                }
            }
            prevDigit[i] = down;
        }
        boolean stopDown = SpectraClient.rtsStop != null && SpectraClient.rtsStop.isDown();
        if (stopDown && !prevStop) {
            String ids = selectedIdsText();
            if (!ids.isEmpty()) send(new SpectraPayloads.MenuActionPayload("rts_stop", ids));
        }
        prevStop = stopDown;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        if (minecraft == null || minecraft.player == null) return;
        // панорама к краям экрана, как в RON
        double yawRad = Math.toRadians(minecraft.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad), rz = -Math.sin(yawRad);
        double step = 2.0;
        if (mouseX < 28) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; }
        if (mouseX > width - 28) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; }
        if (mouseY < 28) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; }
        if (mouseY > height - 28) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; }
        SpectraClientState.clampOffset();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (minecraft == null || minecraft.player == null) return false;
        boolean shift = (event.modifiers() & 1) != 0; // GLFW_MOD_SHIFT в модификаторах события
        boolean alt = (event.modifiers() & 4) != 0; // GLFW_MOD_ALT
        int button = event.button();
        if (button == 2) { // средняя кнопка — панорама камеры протяжкой (RON)
            dragMode = 2;
            dragCurX = event.x();
            dragCurY = event.y();
            return true;
        }
        if (button == 0) {
            if (alt) { // Alt+ЛКМ — панорама вместо выбора (RON)
                dragMode = 2;
                dragCurX = event.x();
                dragCurY = event.y();
                return true;
            }
            Entity hit = raycastEntityAt(event.x(), event.y());
            if (hit instanceof SpectraSoldierEntity se && se.getSoldierId() > 0
                    && minecraft.player.getUUID().equals(se.getOwnerUuid())) {
                int id = se.getSoldierId();
                if (!shift) microSelection.clear();
                if (microSelection.contains(id)) microSelection.remove(id);
                else microSelection.add(id);
                int idx = indexOfSoldier(id);
                if (idx >= 0) microIndex = idx;
                clearWidgets();
                init();
                return true;
            }
            // пустое место — начинаем протяжку выборки рамкой, как в RON
            dragMode = 1;
            dragShift = shift;
            dragStartX = dragCurX = event.x();
            dragStartY = dragCurY = event.y();
            return true;
        }
        if (button == 1) {
            if (alt) { // Alt+ПКМ: протяжка — поворот камеры, короткий клик — attack-move (RON)
                dragMode = 3;
                dragStartX = dragCurX = event.x();
                dragStartY = dragCurY = event.y();
                return true;
            }
            String ids = selectedIdsText();
            if (ids.isEmpty()) {
                markInvalid(event.x(), event.y());
                return true;
            }
            Entity target = raycastEntityAt(event.x(), event.y());
            boolean ordered = false;
            if (target != null && target.isAlive() && !(target instanceof SpectraSoldierEntity)) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_attack", target.getId(), ids));
                ordered = true;
            } else {
                BlockPos bp = raycastBlockPosAt(event.x(), event.y());
                if (bp != null) {
                    send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), ids));
                    ordered = true;
                }
            }
            if (ordered && minecraft != null) minecraft.setScreenAndShow(null); // приказ отдан — экран закрываем
            if (!ordered) markInvalid(event.x(), event.y());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragMode == 1) {
            dragCurX = event.x();
            dragCurY = event.y();
            return true;
        }
        if (dragMode == 2) { // панорама протяжкой (MMB / Alt+ЛКМ), как в RON
            panByScreenDelta(dragX, dragY);
            return true;
        }
        if (dragMode == 3) { // поворот камеры протяжкой Alt+ПКМ
            SpectraClientState.yawOffset += (float) (dragX * 0.3);
            dragCurX = event.x();
            dragCurY = event.y();
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    private void panByScreenDelta(double dx, double dy) {
        if (minecraft == null || minecraft.player == null) return;
        double scale = SpectraClientState.orthoHeight() / Math.max(1, height);
        double yawRad = Math.toRadians(minecraft.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad), rz = -Math.sin(yawRad);
        SpectraClientState.offsetX -= (rx * dx - fx * dy) * scale;
        SpectraClientState.offsetZ -= (rz * dx - fz * dy) * scale;
        SpectraClientState.clampOffset();
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragMode == 1 && event.button() == 0) {
            dragMode = 0;
            finishBoxSelect();
            return true;
        }
        if (dragMode == 2 && (event.button() == 0 || event.button() == 2)) {
            dragMode = 0;
            return true;
        }
        if (dragMode == 3 && event.button() == 1) {
            dragMode = 0;
            if (Math.hypot(event.x() - dragStartX, event.y() - dragStartY) < 6) {
                issueAttackMove(event.x(), event.y());
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    /** Attack-move к курсору (короткий Alt+ПКМ): идти к точке и бить встречных врагов. */
    private void issueAttackMove(double mx, double my) {
        String ids = selectedIdsText();
        if (ids.isEmpty()) {
            markInvalid(mx, my);
            return;
        }
        BlockPos bp = raycastBlockPosAt(mx, my);
        if (bp == null) {
            markInvalid(mx, my);
            return;
        }
        send(new SpectraPayloads.MenuActionPayload("rts_micro_attackmove", bp.getX(), bp.getY(), bp.getZ(), ids));
        if (minecraft != null) minecraft.setScreenAndShow(null);
    }

    private void markInvalid(double x, double y) {
        invalidX = x;
        invalidY = y;
        invalidUntil = System.currentTimeMillis() + 600;
    }

    /** Уголки-маркеры вокруг выбранных бойцов (подсветка выбора как в RON). */
    private void drawSelectionMarkers(GuiGraphicsExtractor context) {
        if (minecraft == null || minecraft.level == null || microSelection.isEmpty()) return;
        double[] out = new double[2];
        for (Entity ent : minecraft.level.entitiesForRendering()) {
            if (!(ent instanceof SpectraSoldierEntity se) || !microSelection.contains(se.getSoldierId())) continue;
            if (!projectToScreen(se.position(), out)) continue;
            int cx = (int) out[0], cy = (int) out[1];
            int s = 9, t = 4, col = 0xFF33FF66;
            context.fill(cx - s, cy - s, cx - s + t, cy - s + 1, col);
            context.fill(cx - s, cy - s, cx - s + 1, cy - s + t, col);
            context.fill(cx + s - t, cy - s, cx + s, cy - s + 1, col);
            context.fill(cx + s - 1, cy - s, cx + s, cy - s + t, col);
            context.fill(cx - s, cy + s - 1, cx - s + t, cy + s, col);
            context.fill(cx - s, cy + s - t, cx - s + 1, cy + s, col);
            context.fill(cx + s - t, cy + s - 1, cx + s, cy + s, col);
            context.fill(cx + s - 1, cy + s - t, cx + s, cy + s, col);
        }
    }

    private void drawInvalidMark(GuiGraphicsExtractor context) {
        if (minecraft == null || System.currentTimeMillis() > invalidUntil) return;
        int cx = (int) invalidX, cy = (int) invalidY;
        int col = 0xFFFF3333;
        for (int i = -6; i <= 6; i++) {
            context.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, col);
            context.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, col);
        }
    }

    private void finishBoxSelect() {
        double x0 = Math.min(dragStartX, dragCurX), x1 = Math.max(dragStartX, dragCurX);
        double y0 = Math.min(dragStartY, dragCurY), y1 = Math.max(dragStartY, dragCurY);
        boolean tiny = (x1 - x0) < 6 && (y1 - y0) < 6;
        if (tiny) {
            if (!dragShift && !microSelection.isEmpty()) {
                microSelection.clear();
                clearWidgets();
                init();
            }
            return;
        }
        if (!dragShift) microSelection.clear();
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return;
        double[] out = new double[2];
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (!(e instanceof SpectraSoldierEntity se) || se.getSoldierId() <= 0) continue;
            if (!minecraft.player.getUUID().equals(se.getOwnerUuid())) continue;
            Vec3 c = se.position().add(0, se.getBbHeight() * 0.5, 0);
            if (projectToScreen(c, out) && out[0] >= x0 && out[0] <= x1 && out[1] >= y0 && out[1] <= y1) {
                microSelection.add(se.getSoldierId());
            }
        }
        clearWidgets();
        init();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // колесо в РТС — зум камеры (контент экрана влезает без скролла)
        SpectraClientState.offsetY = Math.max(-7.0, Math.min(80.0, SpectraClientState.offsetY - scrollY * 4.0));
        return true;
    }

    private int indexOfSoldier(int id) {
        if (snapshot == null) return -1;
        for (int i = 0; i < snapshot.soldiers.size(); i++) {
            if (snapshot.soldiers.get(i).id == id) return i;
        }
        return -1;
    }

    /** Кого касается микро-приказ: все выбранные кликом бойцы, иначе фокусный (◀▶). */
    private String selectedIdsText() {
        if (!microSelection.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (Integer id : microSelection) {
                if (sb.length() > 0) sb.append(',');
                sb.append(id.intValue());
            }
            return sb.toString();
        }
        java.util.List<SpectraSnapshot.SoldierView> all = snapshot == null ? java.util.List.of() : snapshot.soldiers;
        if (microIndex < 0 || microIndex >= all.size()) return "";
        return String.valueOf(all.get(microIndex).id);
    }

    // Ванильный hitResult работает только на ~4.5 блока от тела — в РТС луч строим сами от смещённой камеры.

    private Vec3 rayOrigin() {
        return SpectraClientState.rtsCameraPos(minecraft.player.position(), minecraft.player.getYRot() + SpectraClientState.yawOffset);
    }

    private Vec3 rayDir() {
        return SpectraClientState.rtsViewDir(minecraft.player.getYRot() + SpectraClientState.yawOffset);
    }

    private Vec3 cameraRight(Vec3 fwd) {
        return new Vec3(-fwd.z, 0, fwd.x).normalize();
    }

    private Vec3 cameraUp(Vec3 fwd) {
        return cameraRight(fwd).cross(fwd);
    }

    /** Начало луча через курсор: при ортографии все лучи параллельны, начало смещено по плоскости камеры. */
    private Vec3 cursorRayOrigin(double mx, double my) {
        float yaw = minecraft.player.getYRot() + SpectraClientState.yawOffset;
        Vec3 fwd = SpectraClientState.rtsViewDir(yaw);
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, width) / Math.max(1, height);
        double ndcX = (mx / Math.max(1, width)) * 2.0 - 1.0;
        double ndcY = 1.0 - (my / Math.max(1, height)) * 2.0;
        return rayOrigin()
                .add(cameraRight(fwd).scale(ndcX * aspect * orthoH * 0.5))
                .add(cameraUp(fwd).scale(ndcY * orthoH * 0.5));
    }

    /** Мировая точка -> экранные координаты (линейно, как в ортопроекции; для рамки выбора). */
    private boolean projectToScreen(Vec3 world, double[] out) {
        Vec3 camPos = rayOrigin();
        float yaw = minecraft.player.getYRot() + SpectraClientState.yawOffset;
        Vec3 fwd = SpectraClientState.rtsViewDir(yaw);
        Vec3 v = world.subtract(camPos);
        if (v.dot(fwd) <= 0) return false;
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, width) / Math.max(1, height);
        double halfH = orthoH * 0.5;
        double ndcX = v.dot(cameraRight(fwd)) / (halfH * aspect);
        double ndcY = v.dot(cameraUp(fwd)) / halfH;
        out[0] = (ndcX * 0.5 + 0.5) * width;
        out[1] = (0.5 - ndcY * 0.5) * height;
        return true;
    }

    private Entity raycastEntityAt(double mx, double my) {
        float yaw = minecraft.player.getYRot() + SpectraClientState.yawOffset;
        return raycastEntityDir(cursorRayOrigin(mx, my), SpectraClientState.rtsViewDir(yaw));
    }

    private BlockPos raycastBlockPosAt(double mx, double my) {
        float yaw = minecraft.player.getYRot() + SpectraClientState.yawOffset;
        return raycastBlockPosDir(cursorRayOrigin(mx, my), SpectraClientState.rtsViewDir(yaw));
    }

    private BlockPos raycastBlockPos() {
        return raycastBlockPosDir(rayOrigin(), rayDir());
    }

    private BlockPos raycastBlockPosDir(Vec3 o, Vec3 d) {
        if (minecraft == null || minecraft.level == null) return null;
        for (double t = 0.5; t <= 96.0; t += 0.5) {
            Vec3 pt = o.add(d.scale(t));
            BlockPos bp = BlockPos.containing(pt);
            if (!minecraft.level.getBlockState(bp).isAir()) return bp;
        }
        return null;
    }

    private Entity raycastEntity() {
        return raycastEntityDir(rayOrigin(), rayDir());
    }

    private Entity raycastEntityDir(Vec3 o, Vec3 d) {
        if (minecraft == null || minecraft.level == null) return null;
        Entity best = null;
        double bestT = 96.0;
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (e == minecraft.player || !e.isAlive()) continue;
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            double t = c.subtract(o).dot(d);
            if (t < 0.0 || t > bestT) continue;
            double dist = o.add(d.scale(t)).distanceTo(c);
            double rad = Math.max(e.getBbWidth(), e.getBbHeight()) * 0.75 + 0.5;
            if (dist <= rad) {
                best = e;
                bestT = t;
            }
        }
        return best;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        drawCentered(context, "§6Режим РТС", 24, 0xFFFFFF);
        drawInfo(context, 40);
        drawCentered(context, "§8WASD/края/MMB — обзор, Q/E и Alt+ПКМ — поворот, колесо — зум. ЛКМ — боец, рамка — группа, ПКМ — приказ, Alt+ПКМ клик — в бой.", height / 2 + 104, 0xFF888888);
        drawCentered(context, "§8Тело заменено НПЦ-копией (игрок невидим): его смерть — ваша смерть. Генерал мёртв — РТС недоступен.", height / 2 + 116, 0xFF888888);
        if (dragMode == 1) {
            int x0 = (int) Math.min(dragStartX, dragCurX), x1 = (int) Math.max(dragStartX, dragCurX);
            int y0 = (int) Math.min(dragStartY, dragCurY), y1 = (int) Math.max(dragStartY, dragCurY);
            context.fill(x0, y0, x1, y1, 0x2A00FF88);
            context.fill(x0, y0, x1, y0 + 1, 0xAA00FF88);
            context.fill(x0, y1 - 1, x1, y1, 0xAA00FF88);
            context.fill(x0, y0, x0 + 1, y1, 0xAA00FF88);
            context.fill(x1 - 1, y0, x1, y1, 0xAA00FF88);
        }
        drawSelectionMarkers(context);
        drawInvalidMark(context);
        super.extractRenderState(context);
    }
}
