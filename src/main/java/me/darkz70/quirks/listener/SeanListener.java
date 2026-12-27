package me.darkz70.quirks.listener;

import me.darkz70.quirks.Quirk;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;

/**
 * Причуда «Шон» (1 уровень, просто вкл/выкл):
 * 1. Нет урона от падения.
 * 2. Нет урона от взрывов.
 * 3. Нет кулдауна на эндер-жемчуг и заряды ветра.
 */
public final class SeanListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public SeanListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    private int level(Player player) {
        return plugin.quirks().levelOf(player, Quirk.SEAN);
    }

    /** Нет урона от падения и взрывов (от сущностей и от блоков). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (level(player) < 1) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.FALL
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            event.setCancelled(true);
            if (cause == EntityDamageEvent.DamageCause.FALL) {
                player.setFallDistance(0);
            }
        }
    }

    /** Эндер-жемчуг и заряды ветра без кулдауна: сбрасываем его сразу после броска. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Material material;
        if (event.getEntity() instanceof EnderPearl) {
            material = Material.ENDER_PEARL;
        } else if (event.getEntity() instanceof WindCharge) {
            material = Material.WIND_CHARGE;
        } else {
            return;
        }
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        if (level(player) < 1) return;
        // сбрасываем кулдаун тиком позже — сервер сам выставляет его в процессе обработки броска
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.setCooldown(material, 0);
        });
    }
}
