package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый экран «Власти Спектры»: сводка армии сверху, обновление по снимку с сервера.
 * Снимок приходит после каждого действия — экран перестраивается (setSnapshot).
 */
public abstract class SpectraBaseScreen extends Screen {

    protected SpectraSnapshot snapshot;

    protected SpectraBaseScreen(String titleKey, SpectraSnapshot snapshot) {
        super(Text.translatable(titleKey));
        this.snapshot = snapshot;
    }

    public void setSnapshot(SpectraSnapshot snapshot) {
        this.snapshot = snapshot;
        clearChildren();
        init();
    }

    protected void send(SpectraPayloads.MenuActionPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    protected ButtonWidget addButton(String text, int x, int y, int w, int h, Runnable onPress) {
        ButtonWidget btn = ButtonWidget.builder(Text.literal(text), b -> onPress.run())
                .dimensions(x, y, w, h)
                .build();
        addDrawableChild(btn);
        return btn;
    }

    protected int centerX() {
        return width / 2;
    }

    protected void drawCentered(DrawContext context, String text, int y, int color) {
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(text), width / 2, y, color);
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

    protected void drawInfo(DrawContext context, int startY) {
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
        if (client != null) client.setScreen(new SpectraMainMenuScreen(snapshot));
    }
}
