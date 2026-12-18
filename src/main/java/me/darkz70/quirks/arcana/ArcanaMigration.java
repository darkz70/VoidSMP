package me.darkz70.quirks.arcana;

import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Автозамена СТАРЫХ фолиантов Арканы (бывший вариант «с причудой», тег
 * {@link Keys#arcanaBook}, давно удалён из крафта/выдачи) на единственный
 * актуальный фолиант ({@link ArcanaItems#makeTome}) — у игроков не должно
 * остаться предметов-пустышек, ссылающихся на удалённый формат. Не трогает уже
 * изученный прогресс (стихии, уровни и т.д. — это отдельные поля PlayerData).
 *
 * Срабатывает: один раз при запуске/перезагрузке плагина для всех, кто уже на
 * сервере, и при каждом входе — для тех, кто был офлайн на момент обновления.
 */
public final class ArcanaMigration implements Listener {

    private final VoidQuirksPlugin plugin;

    public ArcanaMigration(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    /** Разовый проход по всем игрокам онлайн — вызывается при включении плагина. */
    public void migrateOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            migrate(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        migrate(event.getPlayer());
    }

    /** Заменяет старые фолианты на новые в основном инвентаре и эндер-сундуке игрока. */
    public int migrate(Player player) {
        int count = migrateContainer(player.getInventory());
        count += migrateContainer(player.getEnderChest());
        if (count > 0) {
            plugin.getLogger().info("Аркана: заменено " + count + " старых фолиантов на новые (без причуды) у "
                    + player.getName() + ".");
        }
        return count;
    }

    private int migrateContainer(Inventory inv) {
        int count = 0;
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            Arcana element = legacyTomeElement(stack);
            if (element == null) continue;
            ItemStack replacement = ArcanaItems.makeTome(element);
            replacement.setAmount(stack.getAmount());
            inv.setItem(i, replacement);
            count++;
        }
        return count;
    }

    /** Старый (удалённый) формат фолианта — тег {@link Keys#arcanaBook}. */
    private static Arcana legacyTomeElement(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(Keys.arcanaBook, PersistentDataType.STRING);
        return Arcana.byId(id);
    }
}
