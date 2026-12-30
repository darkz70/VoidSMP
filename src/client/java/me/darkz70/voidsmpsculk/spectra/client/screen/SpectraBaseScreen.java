package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый экран «Власти Спектры» (mojmap): сводка армии сверху, обновление по снимку с сервера.
 */
public abstract class SpectraBaseScreen extends Screen {

    protected SpectraSnapshot snapshot;

    protected SpectraBaseScreen(String titleKey, SpectraSnapshot snapshot) {
        super(Component.translatable(titleKey));
        this.snapshot = snapshot;
        SpectraClientState.activeBaseScreen = this;
    }

    @Override
    public void removed() {
        if (SpectraClientState.activeBaseScreen == this) SpectraClientState.activeBaseScreen = null;
        super.removed();
    }

    public void setSnapshot(SpectraSnapshot snapshot) {
        this.snapshot = snapshot;
        clearWidgets();
        init();
    }

    protected void send(SpectraPayloads.MenuActionPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    protected Button addButton(String text, int x, int y, int w, int h, Runnable onPress) {
        Button btn = Button.builder(Component.literal(text), b -> onPress.run())
                .bounds(x, y, w, h)
                .build();
        addRenderableWidget(btn);
        return btn;
    }

    protected int centerX() {
        return width / 2;
    }

    protected void drawCentered(GuiGraphicsExtractor context, String text, int y, int color) {
        context.centeredText(font, Component.literal(text), width / 2, y, color);
    }

    protected List<String> infoLines() {
        List<String> lines = new ArrayList<>();
        if (snapshot == null) return lines;
        lines.add("Бойцов: " + snapshot.soldierCount + "/" + snapshot.maxSoldiers
                + "   •   Генерал Obsessed_Spectra: " + (snapshot.generalAlive
                    ? "§aжив"
                    : "§cмёртв, возрождение через " + formatMs(snapshot.generalRespawnRemainingMs)));
        lines.add("Призыв легиона: " + cdText(snapshot.legionCdRemainingMs)
                + "   •   Тотем: " + cdText(snapshot.totemCdRemainingMs)
                + "   •   База: " + (snapshot.hasBase ? "§aзадана" : "§cне задана"));
        lines.add("РТС: " + (snapshot.rtsActive ? "§aактивен (" + modeName(snapshot.rtsMode) + ")" : "§7выключен"));
        return lines;
    }

    protected void drawInfo(GuiGraphicsExtractor context, int startY) {
        int y = startY;
        for (String line : infoLines()) {
            drawCentered(context, line, y, 0xFFAAAAAA);
            y += 12;
        }
    }

    protected String modeName(int mode) {
        return switch (mode) {
            case 1 -> "сопровождение";
            case 2 -> "скручивание";
            default -> "атака";
        };
    }

    protected String cdText(long remainingMs) {
        return remainingMs <= 0 ? "§aготов" : "§e" + formatMs(remainingMs);
    }

    public static String formatMs(long ms) {
        long totalSec = Math.max(0L, ms / 1000L);
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return min > 0 ? (min + " мин " + sec + " с") : (sec + " с");
    }

    protected void backToMain() {
        if (minecraft != null) minecraft.setScreenAndShow(new SpectraMainMenuScreen(snapshot));
    }
}
