package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Экран РТС: атака / сопровождение / скручивание, цель под прицелом, точка отхода.
 * Само смещение вида делается клавишами WASD при закрытом экране (см. SpectraClient).
 */
public class SpectraRtsScreen extends SpectraBaseScreen {

    private int microIndex = 0;

    public SpectraRtsScreen(SpectraSnapshot snapshot) {
        super("spectra.rts.title", snapshot);
    }

    @Override
    protected void init() {
        int w = 220;
        int x = centerX() - w / 2;
        int y = height / 2 - 70;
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
                : (micro.general ? "§5Генерал" : "Боец #" + micro.id));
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
                send(new SpectraPayloads.MenuActionPayload("rts_micro_move", bp.getX(), bp.getY(), bp.getZ(), String.valueOf(micro.id)));
            }
        });
        y += 24;
        addButton("§cМикро: атаковать цель", x, y, w, 20, () -> {
            if (micro == null || minecraft == null || minecraft.player == null) return;
            Entity hit = raycastEntity();
            if (hit != null) {
                send(new SpectraPayloads.MenuActionPayload("rts_micro_attack", hit.getId(), String.valueOf(micro.id)));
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
    }

    // Ванильный hitResult работает только на ~4.5 блока от тела — в РТС луч строим сами от смещённой камеры.

    private Vec3 rayOrigin() {
        var p = minecraft.player;
        return new Vec3(
                p.getX() + SpectraClientState.offsetX,
                p.getY() + 2.62 + SpectraClientState.offsetY,
                p.getZ() + SpectraClientState.offsetZ);
    }

    private Vec3 rayDir() {
        float yawRad = (float) Math.toRadians(minecraft.player.getYRot());
        float pitchRad = (float) Math.toRadians(minecraft.player.getXRot());
        float cp = (float) Math.cos(pitchRad);
        return new Vec3(-Math.sin(yawRad) * cp, -Math.sin(pitchRad), Math.cos(yawRad) * cp);
    }

    private BlockPos raycastBlockPos() {
        if (minecraft == null || minecraft.level == null) return null;
        Vec3 o = rayOrigin(), d = rayDir();
        for (double t = 0.5; t <= 96.0; t += 0.5) {
            Vec3 pt = o.add(d.scale(t));
            BlockPos bp = BlockPos.containing(pt);
            if (!minecraft.level.getBlockState(bp).isAir()) return bp;
        }
        return null;
    }

    private Entity raycastEntity() {
        if (minecraft == null || minecraft.level == null) return null;
        Vec3 o = rayOrigin(), d = rayDir();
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
        drawCentered(context, "§8WASD — вид ±50, пробел/shift — высота ±7. Микро: ◀▶ выбрать бойца, приказы — по прицелу.", height / 2 + 104, 0xFF888888);
        drawCentered(context, "§8Тело стоит на месте: смерть тела = смерть игрока. Генерал мёртв — РТС недоступен.", height / 2 + 116, 0xFF888888);
        super.extractRenderState(context);
    }
}
