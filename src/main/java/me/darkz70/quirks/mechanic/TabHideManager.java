package me.darkz70.quirks.mechanic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * {@code /quirk tab hide|show <игрок>} — админ прячет выбранного игрока из списка
 * игроков (Tab) у ВСЕХ на сервере, пока сам не вернёт его обратно. Bukkit не даёт
 * скрыть игрока ТОЛЬКО из таба, не трогая его видимость в мире — {@link Player#hidePlayer}
 * скрывает сразу и то, и другое (в проекте нет пакетной библиотеки вроде ProtocolLib,
 * чтобы разделить эти два эффекта), поэтому спрятанный игрок становится ещё и
 * невидимым в мире для остальных — но сам играет как обычно (ходит, говорит, бьёт),
 * просто его никто не видит.
 * <p>
 * Список скрытых хранится в config.yml ({@code tab.hidden-players}, список UUID) —
 * переживает перезапуск сервера и автоматически переприменяется на вход: и для
 * самого скрытого (прячем его от всех зашедших), и для новых зрителей (прячем от
 * них всех, кто уже в списке).
 */
public final class TabHideManager implements Listener {

    private final VoidQuirksPlugin plugin;
    private final Set<UUID> hidden = new HashSet<>();

    public TabHideManager(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        for (String raw : plugin.getConfig().getStringList("tab.hidden-players")) {
            try {
                hidden.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) { }
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private void save() {
        List<String> list = new ArrayList<>();
        for (UUID id : hidden) list.add(id.toString());
        plugin.getConfig().set("tab.hidden-players", list);
        plugin.saveConfig();
    }

    public boolean isHidden(UUID id) {
        return hidden.contains(id);
    }

    /** Прячет игрока из таба (и мира) у всех остальных онлайн. true — добавлен впервые. */
    public boolean hide(OfflinePlayer target) {
        boolean added = hidden.add(target.getUniqueId());
        save();
        Player online = target.getPlayer();
        if (online != null) {
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.equals(online)) viewer.hidePlayer(plugin, online);
            }
        }
        return added;
    }

    /** Возвращает игрока в таб (и мир) у всех. true — реально был скрыт. */
    public boolean show(OfflinePlayer target) {
        boolean removed = hidden.remove(target.getUniqueId());
        save();
        Player online = target.getPlayer();
        if (online != null) {
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.equals(online)) viewer.showPlayer(plugin, online);
            }
        }
        return removed;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!joined.isOnline()) return;
            if (hidden.contains(joined.getUniqueId())) {
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    if (!viewer.equals(joined)) viewer.hidePlayer(plugin, joined);
                }
            }
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(joined) && hidden.contains(other.getUniqueId())) {
                    joined.hidePlayer(plugin, other);
                }
            }
        }, 2L);
    }
}
