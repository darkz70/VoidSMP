package me.darkz70.quirks.listener;

import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.ZayceKrol;
import me.darkz70.quirks.mob.ZayceKrol.Role;
import me.darkz70.quirks.util.Msg;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityUnleashEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;

/**
 * Зайцекролы — САМОСТОЯТЕЛЬНАЯ ворода мобов: ванильные кролики не трогаются,
 * колонии спавнит двигатель (ZayceKrolTask). Здесь — удар по царю + перестановка
 * Царя/Учёного на поводке (по заявке Лёши: они должны стоять там, где админ
 * оставил их в последний раз, а не всегда телепортироваться на изначальную точку
 * спавна).
 */
public final class ZayceKrolListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public ZayceKrolListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTsarHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit) || ZayceKrol.roleOf(rabbit) != Role.TSAR) return;
        if (event.getDamager() instanceof Player player) {
            plugin.zayceTask().onTsarHit(rabbit, player);
        }
    }

    /**
     * Удар по ЛЮБОМУ зайцекролу (любой роли, в т.ч. Царю — вместе с {@link #onTsarHit}
     * выше): он сам и все зайцекролы в радиусе 40 блоков на 40 секунд превращаются в
     * «убийцу» (красные глаза, {@code Rabbit.Type.THE_KILLER_BUNNY}, имя не меняется)
     * и гонятся за обидчиком — раньше зайцекролы вообще никак не отвечали на удары.
     */
    @EventHandler(ignoreCancelled = true)
    public void onAnyHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        if (event.getDamager() instanceof Player player) {
            plugin.zayceTask().onZayceHit(rabbit, player);
        }
    }

    /**
     * Зайцекролы любят держаться кучкой у своих (см. {@code ZayceKrolTask#guard} —
     * «держится рядом со своими») и со временем сбиваются в плотную толпу вокруг
     * Царя. Ванильный лимит «entity cramming» тогда начинает бить ВСЕХ, кто стоит
     * на одном блоке, каждый тик — и более слабые роли (Охранник — 12 ХП против
     * 32 у Царя) гибнут за пару секунд без единой ошибки в консоли: именно это
     * Лёша описал как «охранники просто так пропадают». Зайцекролов от давки
     * освобождаем полностью — они не монстры и не должны от неё умирать.
     */
    @EventHandler(ignoreCancelled = true)
    public void onCramming(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.CRAMMING) return;
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        event.setCancelled(true);
    }

    /**
     * Зайцекролы — обычные ванильные кролики по механике, а значит получают урон
     * от падения как и настоящий Rabbit (в т.ч. со скал/построек колонии), хотя
     * по задумке они должны прыгать свободно. По заявке Лёши урон от падения
     * зайцекролам убран полностью — как и с давкой (onCramming) выше.
     */
    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        event.setCancelled(true);
    }

    /**
     * Начало перестановки: Царь и Учёный обычно либо телепортируются домой (Царь),
     * либо вообще без ИИ (Учёный) — поводок не сможет их тащить. Пока ведём на
     * поводке, временно включаем ИИ и отключаем принудительный возврат домой (см.
     * {@code ZayceKrolTask#tsar}/{@code #scientist} — там проверка isLeashed()).
     */
    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent event) {
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        Role role = ZayceKrol.roleOf(rabbit);
        if (role != Role.TSAR && role != Role.SCIENTIST) return;
        // переставлять Царя/Учёного поводком может только админ — иначе любой
        // игрок мог бы утащить их куда угодно
        if (!me.darkz70.quirks.util.Perms.isAdmin(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }
        if (!rabbit.hasAI()) rabbit.setAI(true);
    }

    /**
     * Конец перестановки: где бы его ни отвязали — это и есть новое «последнее место,
     * где админ его оставил», новый дом. Учёному возвращаем полную заморозку ИИ.
     */
    @EventHandler(ignoreCancelled = true)
    public void onUnleash(EntityUnleashEvent event) {
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        Role role = ZayceKrol.roleOf(rabbit);
        if (role != Role.TSAR && role != Role.SCIENTIST) return;
        ZayceKrol.setHome(rabbit, rabbit.getLocation());
        if (role == Role.SCIENTIST) rabbit.setAI(false);
        if (event instanceof PlayerUnleashEntityEvent playerEvent) {
            playerEvent.getPlayer().sendMessage(Msg.color("&a"
                    + (role == Role.TSAR ? "Царь" : "Учёный зайцекрол")
                    + " теперь будет стоять здесь."));
        }
    }
}
