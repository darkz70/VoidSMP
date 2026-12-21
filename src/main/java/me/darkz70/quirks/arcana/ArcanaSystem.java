package me.darkz70.quirks.arcana;

import java.util.ArrayList;
import java.util.List;
import me.darkz70.quirks.PlayerData;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import me.darkz70.quirks.util.ScanUtil;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Ядро НОВОЙ системы магии Arcana: 12 стихий, причуда НЕ требуется — открыта
 * ЛЮБОМУ игроку (достаточно наложить Кристалл фокуса на предмет, см. {@link
 * me.darkz70.quirks.mechanic.BrewTree#focusFusion}). Полностью независима от
 * старой {@link me.darkz70.quirks.magic.MagicSystem} (снова на причуде «Маг»,
 * кастуется отдельным Посохом Стихий) — разные поля PlayerData, разные PDC-ключи,
 * разные слушатели.
 */
public final class ArcanaSystem {

    private final VoidQuirksPlugin plugin;

    public ArcanaSystem(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    public VoidQuirksPlugin plugin() {
        return plugin;
    }

    @Nullable
    public PlayerData data(Player player) {
        return plugin.storage().get(player.getUniqueId());
    }

    public PlayerData dataOrCreate(Player player) {
        PlayerData data = plugin.storage().get(player.getUniqueId());
        if (data == null) {
            data = new PlayerData();
            plugin.storage().put(player.getUniqueId(), data);
        }
        return data;
    }

    /** Формула маны зеркалит старую 6-стихийную систему ({@code MagicSystem#maxMana}) — по заявке Лёши. */
    public int maxMana(int level) {
        return 20 + level * 10;
    }

    /** Реген маны/сек — та же константа, что и у старой магии (настраивается в конфиге). */
    public double manaPerTick() {
        return plugin.getConfig().getDouble("arcana.mana-per-tick", 5);
    }

    /** Список изученных стихий игрока, в фиксированном порядке enum-а. */
    public List<Arcana> learned(Player player) {
        PlayerData data = data(player);
        List<Arcana> list = new ArrayList<>();
        if (data == null) return list;
        for (Arcana a : Arcana.values()) {
            if (data.arcanaLevelOf(a.id()) > 0) list.add(a);
        }
        return list;
    }

    @Nullable
    public Arcana activeElement(Player player) {
        PlayerData data = data(player);
        if (data == null || data.arcanaActive() == null) return null;
        Arcana a = Arcana.byId(data.arcanaActive());
        return (a != null && data.arcanaLevelOf(a.id()) > 0) ? a : null;
    }

    // ---------- изучение стихии фолиантом ----------

    /** Фолиант Арканы: изучить и кастовать может ЛЮБОЙ игрок — причуда не нужна. */
    public boolean learnElement(Player player, Arcana element) {
        PlayerData data = dataOrCreate(player);
        if (data.arcanaLevelOf(element.id()) > 0) {
            Msg.send(player, "arcana-already", "%element%", element.display());
            return false;
        }
        boolean hasAny = !learned(player).isEmpty();
        if (hasAny) {
            boolean anyMastered = learned(player).stream().anyMatch(a -> data.arcanaLevelOf(a.id()) >= 20);
            if (!anyMastered) {
                Msg.send(player, "arcana-need-20");
                return false;
            }
        }
        data.arcanaSetLevel(element.id(), 1);
        data.arcanaSpellIndex(element.id(), 0);
        if (data.arcanaActive() == null) data.arcanaActive(element.id());
        plugin.storage().save();
        Msg.send(player, "arcana-learned", "%element%", element.display(), "%emoji%", element.emoji());
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.8f);
        player.getWorld().spawnParticle(Particle.WITCH, player.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.02);
        return true;
    }

    /** Общий доступ к UI/переключению Арканы: всегда true — причуда не требуется. */
    public boolean canUseArcana(Player player) {
        return true;
    }

    // ---------- переключение стихии / заклинания ----------

    public void cycleElement(Player player) {
        PlayerData data = data(player);
        if (data == null) { Msg.send(player, "arcana-no-element"); return; }
        List<Arcana> list = learned(player);
        if (list.isEmpty()) { Msg.send(player, "arcana-no-element"); return; }
        if (list.size() == 1) {
            data.arcanaActive(list.get(0).id());
            plugin.storage().save();
            Msg.send(player, "arcana-no-other");
            return;
        }
        Arcana current = activeElement(player);
        int idx = current == null ? -1 : list.indexOf(current);
        Arcana next = list.get((idx + 1) % list.size());
        data.arcanaActive(next.id());
        plugin.storage().save();
        Msg.send(player, "arcana-switched", "%element%", next.display(), "%emoji%", next.emoji());
        player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.6f);
    }

    public void cycleSpell(Player player) {
        PlayerData data = data(player);
        Arcana element = activeElement(player);
        if (data == null || element == null) { Msg.send(player, "arcana-no-element"); return; }
        ArcanaSpell[] spells = ArcanaSpells.of(element);
        int level = data.arcanaLevelOf(element.id());
        int current = Math.max(0, Math.min(data.arcanaSpellIndex(element.id()), spells.length - 1));
        for (int step = 1; step <= spells.length; step++) {
            int next = (current + step) % spells.length;
            if (level >= spells[next].requiredLevel()) {
                data.arcanaSpellIndex(element.id(), next);
                plugin.storage().save();
                showBar(player, element, data, next);
                player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.4f);
                return;
            }
        }
    }

    public void showBar(Player player, Arcana element, PlayerData data, int idx) {
        ArcanaSpell spell = ArcanaSpells.of(element)[idx];
        player.sendActionBar(Msg.comp("arcana-bar",
                "%emoji%", element.emoji(),
                "%mana%", String.valueOf((int) Math.floor(data.arcanaMana())),
                "%max%", String.valueOf(maxMana(data.arcanaLevelOf(element.id()))),
                "%element%", element.display(),
                "%spell%", spell.name()));
    }

    // ---------- каст ----------

    public void cast(Player player) {
        PlayerData data = data(player);
        Arcana element = activeElement(player);
        if (data == null || element == null) { Msg.send(player, "arcana-no-element"); return; }
        int level = data.arcanaLevelOf(element.id());
        ArcanaSpell[] spells = ArcanaSpells.of(element);
        int idx = Math.max(0, Math.min(data.arcanaSpellIndex(element.id()), spells.length - 1));
        ArcanaSpell spell = spells[idx];
        if (level < spell.requiredLevel()) {
            Msg.send(player, "arcana-spell-locked", "%spell%", spell.name(), "%level%", String.valueOf(spell.requiredLevel()));
            return;
        }
        // Причуда АдминПро: без кулдаунов и без затрат маны — зеркалит старую 6-стихийную систему.
        boolean freeCast = plugin.magic().cooldownsOff(player.getUniqueId());
        long cdMs = (long) (spell.cooldownSeconds() * 1000);
        if (!freeCast) {
            long remaining = ScanUtil.remaining(player.getUniqueId(), "arcana:" + spell.id(), cdMs);
            if (remaining > 0) {
                Msg.send(player, "arcana-cooldown", "%time%", String.valueOf((remaining + 999) / 1000));
                return;
            }
            if (data.arcanaMana() < spell.mana()) {
                Msg.send(player, "arcana-no-mana", "%need%", String.valueOf((int) spell.mana()));
                return;
            }
            if (!ScanUtil.tryUse(player.getUniqueId(), "arcana:" + spell.id(), cdMs)) return;
            data.arcanaMana(data.arcanaMana() - spell.mana());
        }
        plugin.storage().save();
        ArcanaGeo.castSigil(player, element, level); // #18f: геометрическая фигура под кастером на любой каст
        spell.effect().cast(this, player, element, level);
        showBar(player, element, data, idx);
    }

    // ---------- прокачка стихии (книги прокачки, зеркало старой системы) ----------

    /**
     * Прокачка Арканы зеркалит СТАРУЮ 6-стихийную систему: уровень растёт НЕ
     * автоматически от каста, а вручную — книгой прокачки, которую игрок сам
     * крафтит и тратит (см. {@link me.darkz70.quirks.listener.CraftListener#
     * makeArcanaUpgradeBook}). Диапазоны тиров те же, что у старой магии:
     * 1=1-9, 2=10-19, 3=20-29, 4=30-39, 5=40+. Поднимает уровень ТЕКУЩЕЙ
     * активной стихии игрока (как в старой системе, где стихия всего одна).
     */
    public boolean useUpgradeBook(Player player, int tier) {
        PlayerData data = dataOrCreate(player);
        Arcana element = activeElement(player);
        if (element == null) {
            Msg.send(player, "arcana-no-element");
            return false;
        }
        int min = switch (tier) {
            case 1 -> 1;
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 30;
            default -> 40;
        };
        int max = switch (tier) {
            case 1 -> 9;
            case 2 -> 19;
            case 3 -> 29;
            case 4 -> 39;
            default -> Integer.MAX_VALUE;
        };
        int level = data.arcanaLevelOf(element.id());
        if (level < min) {
            Msg.send(player, "arcana-book-weak", "%min%", String.valueOf(min));
            return false;
        }
        if (level > max) {
            Msg.send(player, "arcana-book-capped", "%max%", String.valueOf(max));
            return false;
        }
        data.arcanaSetLevel(element.id(), level + 1);
        plugin.storage().save();
        Msg.send(player, "arcana-level-up", "%element%", element.display(), "%level%", String.valueOf(level + 1));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
        return true;
    }

    // ---------- реген маны ----------

    public void tickSecond(Player player) {
        if (!canUseArcana(player)) return;
        PlayerData data = data(player);
        Arcana element = activeElement(player);
        if (data == null || element == null) return;
        int level = data.arcanaLevelOf(element.id());
        int max = maxMana(level);
        if (data.arcanaMana() < max) {
            data.arcanaMana(Math.min(max, data.arcanaMana() + manaPerTick()));
        }
    }
}
