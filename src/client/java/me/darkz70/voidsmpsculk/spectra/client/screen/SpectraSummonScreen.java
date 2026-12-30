package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/**
 * Экран призыва: легион целиком (КД 10 мин), телепорт полка к себе, телепорт бойца к себе.
 */
public class SpectraSummonScreen extends SpectraBaseScreen {

    private static final int PAGE_SIZE = 6;
    private int page = 0;

    public SpectraSummonScreen(SpectraSnapshot snapshot) {
        super("spectra.summon.title", snapshot);
    }

    @Override
    protected void init() {
        int w = 280;
        int x = centerX() - w / 2;
        int y = 86 - scrollOff;

        String legionLabel = "§6Призвать легион (вся армия)"
                + (snapshot != null && snapshot.legionCdRemainingMs > 0
                    ? " §7[" + formatMs(snapshot.legionCdRemainingMs) + "]" : " §a[готов]");
        addButton(legionLabel, x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("summon_legion")));
        y += 28;

        if (snapshot == null) {
            contentBottom = y - 8 + scrollOff;
            return;
        }

        // полки -> телепорт к себе
        for (SpectraSnapshot.RegimentView r : snapshot.regiments) {
            String label = "§dПолк «" + r.name + "» (" + r.count + ") — к себе"
                    + (r.locked ? " §7[закреплён]" : (r.enabled ? "" : " §c[выключен]"));
            int regId = r.id;
            addButton(label, x, y, w, 20, () ->
                    send(new SpectraPayloads.MenuActionPayload("summon_regiment", regId)));
            y += 22;
        }

        // бойцы постранично -> телепорт к себе
        List<SpectraSnapshot.SoldierView> soldiers = snapshot.soldiers;
        int pages = Math.max(1, (int) Math.ceil(soldiers.size() / (double) PAGE_SIZE));
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
        int from = page * PAGE_SIZE;
        int to = Math.min(soldiers.size(), from + PAGE_SIZE);
        for (int i = from; i < to; i++) {
            SpectraSnapshot.SoldierView s = soldiers.get(i);
            String label = s.general
                    ? "§5Генерал Obsessed_Spectra — к себе"
                    : "§fБоец #" + s.id + " (" + tierName(s.tier) + ") — к себе"
                        + (s.deployed ? "" : " §7[нет на поле]");
            int sid = s.id;
            addButton(label, x, y, w, 20, () ->
                    send(new SpectraPayloads.MenuActionPayload("summon_soldier", sid)));
            y += 22;
        }

        int half = w / 2 - 2;
        addButton("§7◀", x, y, half, 20, () -> { page = Math.max(0, page - 1); clearWidgets(); init(); });
        addButton("§7▶", x + half + 4, y, half, 20, () -> { page++; clearWidgets(); init(); });
        y += 24;
        addButton("§7Назад", x, y, w, 20, this::backToMain);
        contentBottom = y + 20 + scrollOff;
    }

    private String tierName(int tier) {
        return switch (tier) {
            case 1 -> "алмаз";
            case 2 -> "незерит";
            default -> "без брони";
        };
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        drawCentered(context, "§aПризыв Армии", 24, 0xFFFFFF);
        drawInfo(context, 40);
        super.extractRenderState(context);
    }
}
