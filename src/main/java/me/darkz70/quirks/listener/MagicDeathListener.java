package me.darkz70.quirks.listener;

import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Сообщения о смерти для особых случаев:
 * <ul>
 *   <li>#18i: смерть от ЛЮБОЙ версии «Булавы из Невергейта» (обычная реликвия или
 *   одноразовый двойник — см. {@link MaceListener#recentlyHitByMace}) — ВСЕГДА
 *   показывает одно и то же сообщение, независимо от того, кто бил (даже ОП).</li>
 *   <li>#18j: если жертву убил ОП/админ не булавой — причина в чате подменяется на
 *   «магию», чтобы не светить реальное оружие/способность администратора. Если у
 *   killer-а назначен изменённый ник (см. {@code /gaid nick}) и в нём НЕТ символов
 *   «?», сообщение показывает этот изменённый ник; если ник не менялся (настоящее
 *   имя) или относится к «нику с вопросиками» — как и раньше, личность не раскрывается.</li>
 * </ul>
 */
public final class MagicDeathListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public MagicDeathListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();

        // #18i — безусловный приоритет над любым другим сообщением о смерти.
        if (MaceListener.recentlyHitByMace(victim.getUniqueId())) {
            event.deathMessage(Msg.color(victim.getName() + " был уничтожен Буловой из Невергейта"));
            return;
        }

        Player killer = victim.getKiller();
        if (killer == null) return;
        if (!killer.isOp() && !killer.hasPermission("quirks.admin")) return;

        // #18j — изменённый (без "?") ник killer-а — раскрываем ТОЛЬКО его, личность
        // реального аккаунта всё равно не проявляется нигде.
        String nick = plugin.nicknames().currentNickname(killer);
        if (nick != null && !nick.isBlank() && !nick.contains("?")) {
            event.deathMessage(Msg.color("&5✦ Магия настигла &f" + victim.getName()
                    + "&5 — постарался &d" + nick + "&5."));
            return;
        }
        event.deathMessage(Msg.color("&5✦ Магия настигла &f" + victim.getName() + "&5."));
    }
}
