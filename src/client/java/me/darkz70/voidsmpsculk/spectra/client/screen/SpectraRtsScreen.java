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
    // прямоугольник нижней панели (ставит init, рисует extractRenderState)
    private int panelX0, panelY0, panelX1, panelY1;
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
        // Нижняя панель как в RON (TopdownGui): режимы строкой сверху, приказы — ниже; миникарта слева.
        int panelW = Math.min(500, Math.max(260, width - 170));
        int x = centerX() - panelW / 2;
        int y = height - 152 - scrollOff;
        int bw3 = (panelW - 16) / 3;
        int half = (panelW - 8) / 2;
        int mode = snapshot == null ? -1 : snapshot.rtsMode;
        boolean active = snapshot != null && snapshot.rtsActive;
        panelX0 = x - 8;
        panelY0 = y - 8;
        panelX1 = x + panelW + 8;
        panelY1 = y + 5 * 24 + 8;

        addButton((mode == 0 && active ? "§a▶ " : "§c") + "Атака", x, y, bw3, 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 0)));
        addButton((mode == 1 && active ? "§a▶ " : "§a") + "Сопровождение", x + bw3 + 8, y, bw3, 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 1)));
        addButton((mode == 2 && active ? "§a▶ " : "§9") + "Скручивание", x + 2 * (bw3 + 8), y, panelW - 2 * (bw3 + 8), 20,
                () -> send(new SpectraPayloads.MenuActionPayload("rts_mode", 2)));
        y += 24;
        addButton("§cЦель под прицелом — атаковать", x, y, half, 20, () -> {
            int targetId = -1;
            if (minecraft != null && minecraft.player != null) {
                Entity hit = raycastEntity();
                if (hit != null) targetId = hit.getId();
            }
            send(new SpectraPayloads.MenuActionPayload("set_target", targetId));
            if (minecraft != null) minecraft.setScreenAndShow(null); // приказ отдан — экран закрываем
        });
        y += 24;
        addButton("§9Отход = точка под ногами", x + half + 8, y, panelW - half - 8, 20, () -> {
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
        addButton(microLabel, x + 44, y, panelW - 88, 20, () -> { });
        addButton("▶", x + panelW - 40, y, 40, 20, () -> {
            if (!all.isEmpty()) { microIndex = (microIndex + 1) % all.size(); clearWidgets(); init(); }
        });
        y += 24;
        addButton("§eМикро: идти к прицелу", x, y, half, 20, () -> {
            if (micro == null || minecraft == null || minecraft.player == null) return;
            BlockPos bp = raycastBlockPos();
            if (bp != null) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), selectedIdsText()));
                if (minecraft != null) minecraft.setScreenAndShow(null);
            }
        });
        y += 24;
        addButton("§cМикро: атаковать цель", x + half + 8, y, panelW - half - 8, 20, () -> {
            if (micro == null || minecraft == null || minecraft.player == null) return;
            Entity hit = raycastEntity();
            if (hit != null) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_attack", hit.getId(), selectedIdsText()));
                if (minecraft != null) minecraft.setScreenAndShow(null);
            }
        });
        y += 24;
        addButton("§aВ бой — закрыть меню", x, y, bw3, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(null);
        });
        addButton("§cВыйти из РТС (Esc)", x + bw3 + 8, y, bw3, 20, () -> {
            sendExitRts();
            if (minecraft != null) minecraft.setScreenAndShow(null);
        });
        addButton("§7Назад", x + 2 * (bw3 + 8), y, panelW - 2 * (bw3 + 8), 20, this::backToMain);
        contentBottom = y + 20 + scrollOff;
    }

    // Управление мышью как в Reign of Nether (без построек и их мобов): ЛКМ по своему бойцу —
    // выбрать (Shift — добавить в выбор), ПКМ — приказ выбранным по прицелу, колесо — зум камеры.

    // Группы 1-9 и стоп — как в RON: Ctrl+цифра назначает выбор в группу, цифра выбирает, X — стоп.
    private final java.util.Map<Integer, java.util.Set<Integer>> controlGroups = new java.util.HashMap<>();
    private final boolean[] prevDigit = new boolean[10];
    private boolean prevStop = false;
    // позиция курсора (для непрерывной панорамы к краям в tick, как в RON)
    private double lastMouseX = -1, lastMouseY = -1;
    // плавный перелёт камеры (миникарта/закладки)
    private double animFromX, animFromZ, animToX, animToZ;
    private long animStartMs = 0;
    // закладки камеры F1-F4: [offsetX, offsetZ, yawOffset, offsetY]
    private final java.util.Map<Integer, double[]> bookmarks = new java.util.HashMap<>();
    private final boolean[] prevBookmark = new boolean[5];
    // маркеры приказов в мире (зелёный=идти, красный=атака, оранжевый=attack-move)
    private final java.util.List<OrderMarker> orderMarkers = new java.util.ArrayList<>();

    private static final class OrderMarker {
        final Vec3 pos;
        final long until;
        final int argb;
        OrderMarker(Vec3 pos, int rgb) {
            this.pos = pos;
            this.argb = rgb;
            this.until = System.currentTimeMillis() + 600;
        }
    }

    /** Приказ серверу выйти из РТС (антидубль: кнопка / Esc экрана / Esc в клиентском тике). */
    private void sendExitRts() {
        long now = System.currentTimeMillis();
        if (now - SpectraClientState.lastRtsExitSentMs > 500) {
            SpectraClientState.lastRtsExitSentMs = now;
            send(new SpectraPayloads.MenuActionPayload("rts_exit"));
        }
    }

    /** Esc в РТС-экране = выход из РТС целиком (а не только закрытие экрана). */
    @Override
    public void onClose() {
        sendExitRts();
        super.onClose();
    }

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
        stepPanAnim();
        stepEdgePan();
        handleBookmarks();
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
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
        if (button == 0 && !alt && isOverMinimap(event.x(), event.y())) {
            jumpToMinimap(event.x(), event.y());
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
                if (doubleClick) {
                    // двойной клик: выбрать всех своих того же тира на экране (RON)
                    microSelection.clear();
                    if (se.isGeneralEntity()) {
                        microSelection.add(id);
                    } else {
                        Integer tier = tierOf(id);
                        if (tier != null && snapshot != null) {
                            for (SpectraSnapshot.SoldierView v : snapshot.soldiers) {
                                if (!v.general && v.tier == tier) microSelection.add(v.id);
                            }
                        }
                        if (microSelection.isEmpty()) microSelection.add(id);
                    }
                    int idx = indexOfSoldier(id);
                    if (idx >= 0) microIndex = idx;
                    clearWidgets();
                    init();
                    playClick(1.4f);
                    return true;
                }
                if (!shift) microSelection.clear();
                if (microSelection.contains(id)) microSelection.remove(id);
                else microSelection.add(id);
                int idx = indexOfSoldier(id);
                if (idx >= 0) microIndex = idx;
                clearWidgets();
                init();
                playClick(1.3f);
                return true;
            }
            if (hit != null && hit.isAlive() && isEnemyUnit(hit)) {
                // клик по врагу: подсвеченная цель армии — все идут бить именно её (как в RON)
                send(new SpectraPayloads.MenuActionPayload("set_target", hit.getId()));
                spawnMarker(hit.position(), 0xFF3333);
                playClick(1.1f);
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
            Entity ownHit = raycastEntityAt(event.x(), event.y());
            if (ownHit instanceof SpectraSoldierEntity se2 && se2.getSoldierId() != 0
                    && minecraft.player.getUUID().equals(se2.getOwnerUuid())) {
                // ПКМ по своему: сопровождение — армия строем за ним (как в RON)
                send(new SpectraPayloads.MenuActionPayload("rts_escort", ownHit.getId()));
                spawnMarker(ownHit.position(), 0x33CCFF);
                playClick(1.0f);
                if (minecraft != null) minecraft.setScreenAndShow(null);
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
                spawnMarker(target.position(), 0xFF3333);
                ordered = true;
            } else {
                BlockPos bp = raycastBlockPosAt(event.x(), event.y());
                if (bp != null) {
                    send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), ids));
                    spawnMarker(new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5), 0x33FF66);
                    ordered = true;
                }
            }
            if (ordered) playClick(0.9f);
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
        animStartMs = 0;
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
        spawnMarker(new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5), 0xFFAA33);
        playClick(1.0f);
        if (minecraft != null) minecraft.setScreenAndShow(null);
    }

    private void stepEdgePan() {
        if (minecraft == null || minecraft.player == null || lastMouseX < 0) return;
        double yawRad = Math.toRadians(minecraft.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad), rz = -Math.sin(yawRad);
        double step = Math.max(0.4, SpectraClientState.orthoHeight() * 0.02);
        boolean moved = false;
        if (lastMouseX < 28) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; moved = true; }
        if (lastMouseX > width - 28) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; moved = true; }
        if (lastMouseY < 28) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; moved = true; }
        if (lastMouseY > height - 28) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; moved = true; }
        if (moved) {
            animStartMs = 0;
            SpectraClientState.clampOffset();
        }
    }

    private void startPanAnim(double toX, double toZ) {
        animFromX = SpectraClientState.offsetX;
        animFromZ = SpectraClientState.offsetZ;
        animToX = Math.max(-150.0, Math.min(150.0, toX));
        animToZ = Math.max(-150.0, Math.min(150.0, toZ));
        animStartMs = System.currentTimeMillis();
    }

    private void stepPanAnim() {
        if (animStartMs == 0) return;
        double t = (System.currentTimeMillis() - animStartMs) / 400.0;
        if (t >= 1.0) {
            SpectraClientState.offsetX = animToX;
            SpectraClientState.offsetZ = animToZ;
            animStartMs = 0;
        } else {
            double s = t * t * (3.0 - 2.0 * t);
            SpectraClientState.offsetX = animFromX + (animToX - animFromX) * s;
            SpectraClientState.offsetZ = animFromZ + (animToZ - animFromZ) * s;
        }
        SpectraClientState.clampOffset();
    }

    private void handleBookmarks() {
        boolean ctrl = SpectraClient.rtsCtrl != null && SpectraClient.rtsCtrl.isDown();
        for (int i = 1; i <= 4; i++) {
            KeyMapping km = (SpectraClient.rtsBookmarks != null && i - 1 < SpectraClient.rtsBookmarks.size())
                    ? SpectraClient.rtsBookmarks.get(i - 1) : null;
            boolean down = km != null && km.isDown();
            if (down && !prevBookmark[i]) {
                double[] b = bookmarks.get(i);
                if (ctrl || b == null) {
                    bookmarks.put(i, new double[]{SpectraClientState.offsetX, SpectraClientState.offsetZ,
                            SpectraClientState.yawOffset, SpectraClientState.offsetY});
                } else {
                    SpectraClientState.yawOffset = (float) b[2];
                    SpectraClientState.offsetY = b[3];
                    startPanAnim(b[0], b[1]);
                }
            }
            prevBookmark[i] = down;
        }
    }

    private Integer tierOf(int id) {
        if (snapshot == null) return null;
        for (SpectraSnapshot.SoldierView v : snapshot.soldiers) {
            if (v.id == id) return v.tier;
        }
        return null;
    }

    private void playClick(float pitch) {
        // 26.4: сигнатура SimpleSoundInstance.forUI изменилась — клики звука пока без звука (косметика)
    }

    private void spawnMarker(Vec3 pos, int rgb) {
        orderMarkers.add(new OrderMarker(pos, rgb | 0xFF000000));
        if (orderMarkers.size() > 6) orderMarkers.remove(0);
    }

    private void drawOrderMarkers(GuiGraphicsExtractor context) {
        long now = System.currentTimeMillis();
        orderMarkers.removeIf(m -> now > m.until);
        if (minecraft == null || minecraft.level == null) return;
        double[] out = new double[2];
        for (OrderMarker m : orderMarkers) {
            if (!projectToScreen(m.pos, out)) continue;
            double life = (m.until - now) / 600.0;
            int alpha = (int) (255 * Math.max(0.0, Math.min(1.0, life)));
            int col = (alpha << 24) | (m.argb & 0xFFFFFF);
            int s = (int) (5 + 13 * (1.0 - life));
            int cx = (int) out[0], cy = (int) out[1];
            for (int i = -s; i <= s; i++) {
                context.fill(cx + i, cy - s + Math.abs(i), cx + i + 1, cy - s + Math.abs(i) + 1, col);
                context.fill(cx + i, cy + s - Math.abs(i), cx + i + 1, cy + s - Math.abs(i) + 1, col);
            }
        }
    }

    // Миникарта как в RON: террейn, точки юнитов, рамка обзора; клик — перелёт камеры.
    private static final int MAP_SIZE = 110;
    private static final int MAP_SPAN = 256;

    private boolean isOverMinimap(double mx, double my) {
        int x0 = 12, y0 = height - MAP_SIZE - 12;
        return mx >= x0 && mx < x0 + MAP_SIZE && my >= y0 && my < y0 + MAP_SIZE;
    }

    private void jumpToMinimap(double mx, double my) {
        double dx = (mx - (12 + MAP_SIZE / 2.0)) * ((double) MAP_SPAN / MAP_SIZE);
        double dz = (my - (height - MAP_SIZE - 12 + MAP_SIZE / 2.0)) * ((double) MAP_SPAN / MAP_SIZE);
        startPanAnim(SpectraClientState.offsetX + dx, SpectraClientState.offsetZ + dz);
    }

    private void drawMinimap(GuiGraphicsExtractor context) {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return;
        int mx = 12, my = height - MAP_SIZE - 12;
        Vec3 c = minecraft.player.position();
        context.fill(mx, my, mx + MAP_SIZE, my + MAP_SIZE, 0xCC0A0A0A);
        int cells = 16;
        int cell = MAP_SIZE / cells;
        for (int i = 0; i < cells; i++) {
            for (int j = 0; j < cells; j++) {
                int wx = (int) Math.floor(c.x) + (i - cells / 2) * (MAP_SPAN / cells);
                int wz = (int) Math.floor(c.z) + (j - cells / 2) * (MAP_SPAN / cells);
                BlockPos hp = minecraft.level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new BlockPos(wx, 0, wz));
                int col = minimapColor(minecraft.level.getBlockState(hp.below()));
                context.fill(mx + i * cell, my + j * cell, mx + i * cell + cell, my + j * cell + cell, col);
            }
        }
        for (Entity e : minecraft.level.entitiesForRendering()) {
            int col = 0;
            int sz = 3;
            if (e instanceof SpectraSoldierEntity se && se.getSoldierId() > 0
                    && minecraft.player.getUUID().equals(se.getOwnerUuid())) {
                col = se.isGeneralEntity() ? 0xFF33DDFF : 0xFF33FF66;
                sz = se.isGeneralEntity() ? 4 : 3;
            } else if (e instanceof net.minecraft.world.entity.player.Player) {
                if (e == minecraft.player) continue;
                col = 0xFFFF3333;
            } else if (e instanceof net.minecraft.world.entity.monster.Monster) {
                col = 0xFFFF9933;
            }
            if (col == 0) continue;
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (Math.abs(dx) > MAP_SPAN / 2.0 || Math.abs(dz) > MAP_SPAN / 2.0) continue;
            int px = mx + (int) ((dx / MAP_SPAN + 0.5) * MAP_SIZE);
            int py = my + (int) ((dz / MAP_SPAN + 0.5) * MAP_SIZE);
            context.fill(px - sz / 2, py - sz / 2, px - sz / 2 + sz, py - sz / 2 + sz, col);
        }
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, width) / Math.max(1, height);
        int vw = (int) (orthoH * aspect / MAP_SPAN * MAP_SIZE);
        int vh = (int) (orthoH / MAP_SPAN * MAP_SIZE);
        int cx = mx + MAP_SIZE / 2, cy = my + MAP_SIZE / 2;
        int frame = 0x99FFFFFF;
        context.fill(cx - vw / 2, cy - vh / 2, cx + vw / 2, cy - vh / 2 + 1, frame);
        context.fill(cx - vw / 2, cy + vh / 2 - 1, cx + vw / 2, cy + vh / 2, frame);
        context.fill(cx - vw / 2, cy - vh / 2, cx - vw / 2 + 1, cy + vh / 2, frame);
        context.fill(cx + vw / 2 - 1, cy - vh / 2, cx + vw / 2, cy + vh / 2, frame);
        context.fill(mx, my, mx + MAP_SIZE, my + 1, 0xFF555555);
        context.fill(mx, my + MAP_SIZE - 1, mx + MAP_SIZE, my + MAP_SIZE, 0xFF555555);
        context.fill(mx, my, mx + 1, my + MAP_SIZE, 0xFF555555);
        context.fill(mx + MAP_SIZE - 1, my, mx + MAP_SIZE, my + MAP_SIZE, 0xFF555555);
    }

    private int minimapColor(net.minecraft.world.level.block.state.BlockState st) {
        try {
            if (!st.getFluidState().isEmpty()) {
                return st.getFluidState().isSourceOfType(net.minecraft.world.level.material.Fluids.LAVA) ? 0xFFE65C00 : 0xFF2A4FD7;
            }
            if (st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) return 0xFF3E7A2E;
            if (st.is(net.minecraft.world.level.block.Blocks.SAND) || st.is(net.minecraft.world.level.block.Blocks.RED_SAND)) return 0xFFD9C98A;
            return 0xFF5A5A4A;
        } catch (Throwable t) {
            return 0xFF3A3A3A;
        }
    }

    /** Враг для клика-цели: чужие игроки, монстры (Enemy), чужие Спектры. Своих и себя — нет. */
    private boolean isEnemyUnit(Entity ent) {
        if (minecraft == null || minecraft.player == null || ent == minecraft.player) return false;
        if (ent instanceof SpectraSoldierEntity se) {
            return se.getOwnerUuid() != null && !se.getOwnerUuid().equals(minecraft.player.getUUID());
        }
        if (ent instanceof net.minecraft.world.entity.player.Player) return true;
        return ent instanceof net.minecraft.world.entity.monster.Enemy;
    }

    private Entity entityByNetworkId(int id) {
        if (minecraft == null || minecraft.level == null || id <= 0) return null;
        for (Entity ent : minecraft.level.entitiesForRendering()) {
            if (ent.getId() == id) return ent;
        }
        return null;
    }

    private void drawCornerMarker(GuiGraphicsExtractor context, Vec3 pos, int size, int col) {
        double[] out = new double[2];
        if (!projectToScreen(pos, out)) return;
        int cx = (int) out[0], cy = (int) out[1];
        int s = size, t = 5;
        context.fill(cx - s, cy - s, cx - s + t, cy - s + 1, col);
        context.fill(cx - s, cy - s, cx - s + 1, cy - s + t, col);
        context.fill(cx + s - t, cy - s, cx + s, cy - s + 1, col);
        context.fill(cx + s - 1, cy - s, cx + s, cy - s + t, col);
        context.fill(cx - s, cy + s - 1, cx - s + t, cy + s, col);
        context.fill(cx - s, cy + s - t, cx - s + 1, cy + s, col);
        context.fill(cx + s - t, cy + s - 1, cx + s, cy + s, col);
        context.fill(cx + s - 1, cy + s - t, cx + s, cy + s, col);
    }

    /** HP-бары над всеми повреждёнными своими (выбранные уже отрисованы с уголками). */
    private void drawDamagedBars(GuiGraphicsExtractor context) {
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return;
        double[] out = new double[2];
        for (Entity ent : minecraft.level.entitiesForRendering()) {
            if (!(ent instanceof SpectraSoldierEntity se) || se.getSoldierId() <= 0) continue;
            if (!minecraft.player.getUUID().equals(se.getOwnerUuid())) continue;
            if (microSelection.contains(se.getSoldierId())) continue;
            if (se.getHealth() >= se.getMaxHealth()) continue;
            if (!projectToScreen(se.position(), out)) continue;
            float frac = se.getMaxHealth() > 0 ? se.getHealth() / se.getMaxHealth() : 1.0f;
            int bw = 26;
            int cx = (int) out[0], cy = (int) out[1];
            int bx = cx - bw / 2, by = cy - 15;
            context.fill(bx, by, bx + bw, by + 3, 0xAA000000);
            int fw = (int) (bw * frac);
            if (fw > 0) {
                int barCol = frac > 0.5f ? 0xFF33FF66 : (frac > 0.25f ? 0xFFFFCC33 : 0xFFFF3333);
                context.fill(bx, by, bx + fw, by + 3, barCol);
            }
        }
    }

    /** Подсветка цели (красная) и сопровождаемого (голубая) — как выделение юнита в RON. */
    private void drawTargetMarkers(GuiGraphicsExtractor context) {
        if (snapshot == null || minecraft == null || minecraft.level == null) return;
        Entity target = entityByNetworkId(snapshot.rtsTargetEntityId);
        if (target != null && target.isAlive()) {
            drawCornerMarker(context, target.position().add(0, target.getBbHeight() + 0.3, 0), 13, 0xFFFF4040);
        }
        Entity escort = entityByNetworkId(snapshot.escortEntityId);
        if (escort != null && escort.isAlive()) {
            drawCornerMarker(context, escort.position().add(0, escort.getBbHeight() + 0.3, 0), 13, 0xFF33CCFF);
        }
    }

    private String shortName(Entity ent) {
        String n = ent.getName() != null ? ent.getName().getString() : "?";
        return n.length() > 18 ? n.substring(0, 18) : n;
    }

    private String targetStatusText() {
        if (snapshot == null) return "";
        String t = "Цель: —";
        Entity te = entityByNetworkId(snapshot.rtsTargetEntityId);
        if (te != null && te.isAlive()) t = "Цель: §c" + shortName(te);
        String e2 = "Сопровождение: —";
        Entity ee = entityByNetworkId(snapshot.escortEntityId);
        if (ee != null && ee.isAlive()) e2 = "Сопровождение: §b" + shortName(ee);
        return t + "   •   " + e2;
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
            // HP-бар над выбранным, как у юнитов в RON
            float frac = se.getMaxHealth() > 0 ? se.getHealth() / se.getMaxHealth() : 1.0f;
            int bw = 26;
            int bx = cx - bw / 2, by = cy - 15;
            context.fill(bx, by, bx + bw, by + 3, 0xAA000000);
            int fw = (int) (bw * frac);
            if (fw > 0) {
                int barCol = frac > 0.5f ? 0xFF33FF66 : (frac > 0.25f ? 0xFFFFCC33 : 0xFFFF3333);
                context.fill(bx, by, bx + fw, by + 3, barCol);
            }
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
        // колесо над панелью кнопок листает меню; над миром/миникартой — зум камеры
        boolean overPanel = panelX1 > panelX0
                && mouseX >= panelX0 - 4 && mouseX <= panelX1 + 4
                && mouseY >= panelY0 - 4 && mouseY <= panelY1 + 4;
        if (overPanel && maxScroll() > 0 && super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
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
        drawCentered(context, targetStatusText(), Math.max(36, panelY0 - 42), 0xFFCCCCCC);
        drawCentered(context, "§8WASD/края/MMB — обзор, Q/E и Alt+ПКМ — поворот, колесо — зум. ЛКМ — боец/цель, рамка — группа, ПКМ — приказ/сопровождение, Alt+ПКМ клик — в бой. Esc — выход из РТС.", Math.max(60, panelY0 - 30), 0xFF888888);
        drawCentered(context, "§8Тело заменено НПЦ-копией (игрок невидим): его смерть — ваша смерть. Генерал мёртв — РТС недоступен.", Math.max(72, panelY0 - 18), 0xFF888888);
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
        drawDamagedBars(context);
        drawInvalidMark(context);
        drawTargetMarkers(context);
        if (panelX1 > panelX0) {
            context.fill(panelX0, panelY0, panelX1, panelY1, 0xCC0D0D14);
            context.fill(panelX0, panelY0, panelX1, panelY0 + 1, 0xFF3A5A78);
            context.fill(panelX0, panelY1 - 1, panelX1, panelY1, 0xFF3A5A78);
            context.fill(panelX0, panelY0, panelX0 + 1, panelY1, 0xFF3A5A78);
            context.fill(panelX1 - 1, panelY0, panelX1, panelY1, 0xFF3A5A78);
        }
        super.extractRenderState(context);
        drawOrderMarkers(context);
        drawMinimap(context);
    }
}
