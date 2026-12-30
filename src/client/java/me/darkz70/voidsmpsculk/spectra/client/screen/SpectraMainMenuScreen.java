package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Главное меню по G: 1) РТС 2) Управление армией 3) Призыв армии.
 */
public class SpectraMainMenuScreen extends SpectraBaseScreen {

    public SpectraMainMenuScreen(SpectraSnapshot snapshot) {
        super("spectra.menu.title", snapshot);
    }

    @Override
    protected void init() {
        int w = 220;
        int x = centerX() - w / 2;
        int y = height / 2 - 46 - scrollOff;

        addButton("§6Режим РТС", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(new SpectraRtsScreen(snapshot));
        });
        y += 24;
        addButton("§bУправление Армией", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(new SpectraArmyScreen(snapshot));
        });
        y += 24;
        addButton("§aПризыв Армии", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(new SpectraSummonScreen(snapshot));
        });
        y += 24;
        addButton("§eТочка базы = здесь", x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("set_base")));
        y += 24;
        if (snapshot != null && snapshot.rtsActive) {
            addButton("§cВыйти из РТС", x, y, w, 20, () -> {
                send(new SpectraPayloads.MenuActionPayload("rts_exit"));
                if (minecraft != null) minecraft.setScreenAndShow(null);
            });
            y += 24;
        }
        addButton("§7Закрыть", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreenAndShow(null);
        });
        contentBottom = y + 20 + scrollOff;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        drawCentered(context, "§5Власть Спектры", 24, 0xFFFFFF);
        drawInfo(context, 40);
        super.extractRenderState(context);
    }
}
