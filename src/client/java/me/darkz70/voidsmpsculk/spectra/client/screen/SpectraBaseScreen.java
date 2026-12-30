package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый экран «Власти Спектры» (mojmap): сводка армии сверху, обновление по снимку с сервера.
 */
public abstract class SpectraBaseScreen extends Screen {

    protected SpectraSnapshot snapshot;

    /** Вертикальный скролл содержимого (колесо мыши): сдвиг пересобирает экран. */
    protected int scrollOff = 0;
    /** Нижняя граница содержимого без сдвига (выставляют экраны в конце init). */
    protected int contentBottom = 0;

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
        scrollOff = Math.min(scrollOff, maxScroll());
        clearWidgets();
        init();
    }

    protected int maxScroll() {
        return Math.max(0, contentBottom - (height - 4));
    }

    /** Перед пересборкой при скролле сохранить тексты полей (переопределяют экраны с EditBox). */
    protected void saveInputs() {
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = maxScroll();
        if (max <= 0) return false;
        int delta = (int) Math.round(scrollY * 30.0);
        if (delta == 0) return true;
        int next = Math.max(0, Math.min(max, scrollOff - delta));
        if (next != scrollOff) {
            scrollOff = next;
            saveInputs();
            clearWidgets();
            init();
        }
        return true;
    }

    // --- Полоса прокрутки справа: клик/протяжка ползунка листает содержимое ---
    private boolean draggingScrollbar = false;
    private double scrollbarGrab = 0; // смещение точки захвата от верха ползунка

    protected int scrollThumbHeight() {
        int max = maxScroll();
        if (max <= 0 || height <= 0) return height;
        return Math.max(16, height * height / (height + max));
    }

    protected int scrollThumbTop() {
        int max = maxScroll();
        if (max <= 0 || height <= 0) return 0;
        int th = scrollThumbHeight();
        return (int) ((height - th) * (scrollOff / (double) max));
    }

    private boolean overScrollbar(double mx, double my) {
        return maxScroll() > 0 && height > 0 && mx >= width - 10 && mx <= width && my >= 0 && my <= height;
    }

    private void scrollToThumbTop(double thumbTop) {
        int max = maxScroll();
        int th = scrollThumbHeight();
        int range = Math.max(1, height - th);
        double frac = Math.max(0.0, Math.min(1.0, thumbTop / (double) range));
        int next = (int) Math.round(frac * max);
        if (next != scrollOff) {
            scrollOff = next;
            saveInputs();
            clearWidgets();
            init();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && overScrollbar(event.x(), event.y())) {
            int th = scrollThumbHeight();
            int top = scrollThumbTop();
            if (event.y() >= top && event.y() <= top + th) {
                scrollbarGrab = event.y() - top; // схватили ползунок — тянем
            } else {
                scrollbarGrab = th / 2.0; // клик по дорожке — прыжок ползунка к курсору
                scrollToThumbTop(event.y() - scrollbarGrab);
            }
            draggingScrollbar = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollToThumbTop(event.y() - scrollbarGrab);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        super.extractRenderState(context);
        int max = maxScroll();
        if (max > 0 && height > 0) {
            int thumbH = scrollThumbHeight();
            int thumbY = scrollThumbTop();
            context.fill(width - 8, 0, width - 1, height, 0x55000000);
            context.fill(width - 8, thumbY, width - 1, thumbY + thumbH,
                    draggingScrollbar ? 0xFFDDFFFF : 0xAAFFFFFF);
        }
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
