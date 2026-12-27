package me.darkz70.quirks.listener;

import me.darkz70.quirks.PlayerData;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Заход/выход/респаун: применяем пассивки и раскладку инвентаря. */
public final class SessionListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public SessionListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // OP-игрок входит тихо: без сообщения и невидим в табе для всех
        if (player.isOp()) {
            event.joinMessage(null);
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.unlistPlayer(player);
            }
        }
        // #18g/18h: ник (если назначен) — и в сообщении о входе, и в табе; настоящее
        // имя нигде не светится. #18g: игрок, скрытый через /gaid hidetab, невидим
        // в табе остальным (как и OP) — ниже же прячем от НОВОГО игрока всех уже
        // online скрытых/OP (раньше это применялось только в момент их собственного
        // входа, и свежеприсоединившийся видел их как обычно).
        PlayerData joinedData = plugin.storage().get(player.getUniqueId());
        String nick = joinedData == null ? null : joinedData.nickname();
        boolean hiddenSelf = joinedData != null && joinedData.tabHidden();
        if (hiddenSelf && !player.isOp()) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(player)) other.unlistPlayer(player);
            }
        }
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) continue;
            PlayerData otherData = plugin.storage().get(other.getUniqueId());
            if (other.isOp() || (otherData != null && otherData.tabHidden())) {
                player.unlistPlayer(other);
            }
        }
        if (!player.isOp() && nick != null && !nick.isBlank()) {
            // не светим настоящий аккаунт — сообщение о входе показывает ник, а не реальный ник
            net.kyori.adventure.text.Component message = net.kyori.adventure.text.Component.text()
                    .append(me.darkz70.quirks.util.Msg.color(nick))
                    .append(net.kyori.adventure.text.Component.text(" присоединился к игре",
                            net.kyori.adventure.text.format.NamedTextColor.YELLOW))
                    .build();
            event.joinMessage(message);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                me.darkz70.quirks.mechanic.ResourcePackServer.sendTo(player, plugin);
            }
        }, 20L);

        plugin.loreTab().apply(player); // «Лор»-баннер в табе (если включён глобально)

        PlayerData data = plugin.storage().get(player.getUniqueId());
        if (data == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.quirks().applyAll(player, data);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (player.isOp()) {
            event.quitMessage(null); // OP выходит тихо
        } else {
            PlayerData data = plugin.storage().get(player.getUniqueId());
            String nick = data == null ? null : data.nickname();
            if (nick != null && !nick.isBlank()) {
                // симметрично входу — сообщение о выходе тоже не светит настоящий ник
                net.kyori.adventure.text.Component message = net.kyori.adventure.text.Component.text()
                        .append(me.darkz70.quirks.util.Msg.color(nick))
                        .append(net.kyori.adventure.text.Component.text(" покинул игру",
                                net.kyori.adventure.text.format.NamedTextColor.YELLOW))
                        .build();
                event.quitMessage(message);
            }
        }
        plugin.storage().save();
    }

    /** Восстановить видимость обычного игрока в табе (на всякий случай после снятия OP вручную). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinRelist(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        if (joined.isOp()) return;
        PlayerData data = plugin.storage().get(joined.getUniqueId());
        if (data != null && data.tabHidden()) return; // явно скрыт через /gaid hidetab — не возвращаем в таб
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.isListed(joined)) other.listPlayer(joined);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        PlayerData data = plugin.storage().get(player.getUniqueId());
        if (data == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.quirks().applyAll(player, data);
            }
        }, 5L);
    }
}
