package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Экран РТС: атака / сопровождение / скручивание, цель под прицелом, точка отхода.
 * Само смещение вида делается клавишами WASD при закрытом экране (см. SpectraClient).
 */
public class SpectraRtsScreen extends SpectraBaseScreen {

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
            if (minecraft != null && minecraft.hitResult instanceof EntityHitResult ehr
                    && ehr.getType() == HitResult.Type.ENTITY) {
                targetId = ehr.getEntity().getId();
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
        addButton("§aВ бой — закрыть меню", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreen(null);
        });
        y += 24;
        addButton("§7Выйти из РТС", x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("rts_exit")));
        y += 24;
        addButton("§7Назад", x, y, w, 20, this::backToMain);
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        drawCentered(context, "§6Режим РТС", 24, 0xFFFFFF);
        drawInfo(context, 40);
        drawCentered(context, "§8WASD — вид ±50, пробел/shift — высота ±7. Спам шифта выкидывает из РТС.", height / 2 + 104, 0xFF888888);
        drawCentered(context, "§8Тело стоит на месте: смерть тела = смерть игрока. Генерал мёртв — РТС недоступен.", height / 2 + 116, 0xFF888888);
        super.render(context, mouseX, mouseY, delta);
    }
}
