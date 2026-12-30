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
        int y = height / 2 - 46;

        addButton("§6Режим РТС", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreen(new SpectraRtsScreen(snapshot));
        });
        y += 24;
        addButton("§bУправление Армией", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreen(new SpectraArmyScreen(snapshot));
        });
        y += 24;
        addButton("§aПризыв Армии", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreen(new SpectraSummonScreen(snapshot));
        });
        y += 24;
        addButton("§eТочка базы = здесь", x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("set_base")));
        y += 24;
        addButton("§7Закрыть", x, y, w, 20, () -> {
            if (minecraft != null) minecraft.setScreen(null);
        });
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        drawCentered(context, "§5Власть Спектры", 24, 0xFFFFFF);
        drawInfo(context, 40);
        super.render(context, mouseX, mouseY, delta);
    }
}
