package me.darkz70.quirks.task;

import me.darkz70.quirks.PlayerData;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mechanic.ParticleTrail;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Косметические трейлы частиц (/gaid → «Трейлы частиц», доступно ЛЮБОМУ игроку) —
 * раз в 6 тиков спавнит выбранную частицу под ногами каждого онлайн-игрока с
 * выбранным трейлом. Чисто визуально, никаких эффектов/урона/баффов.
 */
public final class ParticleTrailTask extends BukkitRunnable {

    private final VoidQuirksPlugin plugin;

    public ParticleTrailTask(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerData data = plugin.storage().get(player.getUniqueId());
            if (data == null) continue;
            String trailId = data.particleTrail();
            if (trailId == null) continue;
            ParticleTrail trail = ParticleTrail.byId(trailId);
            if (trail == null) continue;
            Location at = player.getLocation().add(0, 0.15, 0);
            if (trail.color() != null) {
                player.getWorld().spawnParticle(trail.particle(), at, 3, 0.3, 0.1, 0.3, 0,
                        new Particle.DustOptions(trail.color(), trail.dustSize()));
            } else {
                player.getWorld().spawnParticle(trail.particle(), at, 3, 0.3, 0.1, 0.3, 0.01);
            }
        }
    }
}
