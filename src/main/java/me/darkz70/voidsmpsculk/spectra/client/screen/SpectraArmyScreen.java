package me.darkz70.voidsmpsculk.spectra.client.screen;

import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Управление армией: создание бойцов, экипировка, полки (создать/вкл-выкл/переименовать),
 * назначение бойцов в полки. Генерал не отключается и не экипируется.
 *
 * Логика кликов по полку:
 *  - выбран боец  -> назначить его в этот полк;
 *  - боец не выбран -> переключить enabled полка (+ выбрать полк для переименования).
 */
public class SpectraArmyScreen extends SpectraBaseScreen {

    private static final int PAGE_SIZE = 5;

    private TextFieldWidget nameField;
    private String savedNameText = "";
    private int selectedSoldier = -1;
    private int selectedRegiment = -1;
    private int soldierPage = 0;

    public SpectraArmyScreen(SpectraSnapshot snapshot) {
        super("spectra.army.title", snapshot);
    }

    @Override
    public void setSnapshot(SpectraSnapshot snapshot) {
        if (nameField != null) savedNameText = nameField.getText();
        super.setSnapshot(snapshot);
    }

    @Override
    protected void init() {
        int w = 300;
        int x = centerX() - w / 2;
        int half = w / 2 - 2;
        int y = 84;

        addButton("§aСоздать бойца §7(1 блок алмаза + 2 золотых яблока)", x, y, w, 20, () ->
                send(new SpectraPayloads.MenuActionPayload("create_soldier")));
        y += 24;

        // поле имени полка
        nameField = new TextFieldWidget(textRenderer, x, y, w - 130, 20, Text.literal("Имя полка"));
        nameField.setMaxLength(32);
        nameField.setText(savedNameText);
        nameField.setPlaceholder(Text.literal("Имя полка"));
        addDrawableChild(nameField);
        addButton("§dСоздать полк", x + w - 124, y, 60, 20, () -> {
            send(new SpectraPayloads.MenuActionPayload("create_regiment", nameField.getText()));
        });
        addButton("§dПереименовать", x + w - 60, y, 60, 20, () -> {
            if (selectedRegiment >= 0) {
                send(new SpectraPayloads.MenuActionPayload("rename_regiment", selectedRegiment, nameField.getText()));
            }
        });
        y += 26;

        if (snapshot == null) {
            addButton("§7Назад", x, y, w, 20, this::backToMain);
            return;
        }

        // список бойцов (страница)
        List<SpectraSnapshot.SoldierView> soldiers = snapshot.soldiers;
        int pages = Math.max(1, (int) Math.ceil(soldiers.size() / (double) PAGE_SIZE));
        if (soldierPage >= pages) soldierPage = pages - 1;
        if (soldierPage < 0) soldierPage = 0;
        int from = soldierPage * PAGE_SIZE;
        int to = Math.min(soldiers.size(), from + PAGE_SIZE);

        for (int i = from; i < to; i++) {
            SpectraSnapshot.SoldierView s = soldiers.get(i);
            String label = s.general
                    ? "§5Генерал Obsessed_Spectra (не отключается)"
                    : (s.id == selectedSoldier ? "§a▶ " : "§f")
                        + "Боец #" + s.id + " • " + tierName(s.tier)
                        + " • полк: " + regimentName(s.regimentId)
                        + (s.deployed ? "" : " §7[нет на поле]");
            int sid = s.id;
            boolean isGeneral = s.general;
            addButton(label, x, y, w, 20, () -> {
                selectedSoldier = isGeneral ? -1 : sid;
                clearChildren();
                init();
            });
            y += 22;
        }

        addButton("§7◀", x, y, half, 20, () -> { soldierPage = Math.max(0, soldierPage - 1); savedNameText = nameField.getText(); clearChildren(); init(); });
        addButton("§7▶", x + half + 4, y, half, 20, () -> { soldierPage++; savedNameText = nameField.getText(); clearChildren(); init(); });
        y += 24;

        // экипировка выбранного
        addButton("§bАлмазный сет §7(1 алмаз)", x, y, half, 20, () -> {
            if (selectedSoldier >= 0) send(new SpectraPayloads.MenuActionPayload("equip", selectedSoldier, 1));
        });
        addButton("§4Незеритовый сет §7(1 слиток)", x + half + 4, y, half, 20, () -> {
            if (selectedSoldier >= 0) send(new SpectraPayloads.MenuActionPayload("equip", selectedSoldier, 2));
        });
        y += 24;

        // полки
        if (snapshot.regiments.isEmpty()) {
            drawCenteredLater("§7Полков нет — создай полк выше", y + 5);
            y += 22;
        } else {
            for (SpectraSnapshot.RegimentView r : snapshot.regiments) {
                String label = (r.id == selectedRegiment ? "§a▶ " : "§d")
                        + "Полк «" + r.name + "» (" + r.count + ")"
                        + (r.locked ? " §7[закреплён]" : (r.enabled ? " §a[вкл]" : " §c[выкл]"));
                int regId = r.id;
                boolean locked = r.locked;
                boolean enabled = r.enabled;
                addButton(label, x, y, w, 20, () -> {
                    selectedRegiment = regId;
                    if (selectedSoldier >= 0) {
                        send(new SpectraPayloads.MenuActionPayload("assign", selectedSoldier, regId));
                    } else if (!locked) {
                        send(new SpectraPayloads.MenuActionPayload("toggle_regiment", regId, enabled ? 0 : 1));
                    }
                });
                y += 22;
            }
        }

        if (selectedSoldier >= 0) {
            addButton("§7Снять выбранного с полка/сброс выбора", x, y, w, 20, () -> {
                send(new SpectraPayloads.MenuActionPayload("assign", selectedSoldier, -1));
                selectedSoldier = -1;
            });
            y += 22;
        }

        addButton("§7Назад", x, y, w, 20, this::backToMain);
    }

    // Текст без кнопки рисуем отложенно в render(), здесь просто запоминаем через drawInfo-подобный механизм:
    private String pendingNote = null;
    private int pendingNoteY = 0;

    private void drawCenteredLater(String text, int y) {
        pendingNote = text;
        pendingNoteY = y;
    }

    private String regimentName(int regimentId) {
        if (snapshot == null || regimentId < 0) return "—";
        for (SpectraSnapshot.RegimentView r : snapshot.regiments) {
            if (r.id == regimentId) return r.name;
        }
        return "—";
    }

    private String tierName(int tier) {
        return switch (tier) {
            case 1 -> "алмазный сет";
            case 2 -> "незеритовый сет";
            default -> "без брони";
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        drawCentered(context, "§bУправление Армией", 24, 0xFFFFFF);
        drawInfo(context, 40);
        drawCentered(context, "§8Выбери бойца, затем кликни полк — назначится. Без бойца клик по полку вкл/выкл его.", 70, 0xFF888888);
        if (pendingNote != null) {
            drawCentered(context, pendingNote, pendingNoteY, 0xFF888888);
            pendingNote = null;
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void removed() {
        super.removed();
        if (nameField != null) savedNameText = nameField.getText();
    }
}
