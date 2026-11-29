package me.darkz70.quirks.task;

import me.darkz70.quirks.PlayerData;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mechanic.ParticleTrail;
import me.darkz70.quirks.util.Perms;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Косметические трейлы частиц (/gaid → «Трейлы частиц», по умолчанию доступно
 * ЛЮБОМУ игроку) — спавнит выбранную частицу под ногами каждого онлайн-игрока с
 * выбранным трейлом. Чисто визуально, никаких эффектов/урона/баффов.
 *
 * <p>#1 бэклога: частота (раз в сколько тиков), количество частиц за раз и то,
 * для кого вообще работают трейлы (все / только админы) — НЕ хардкод, а живые
 * настройки {@code particle-trails.*} в config.yml, редактируемые кнопками в
 * /gaid → Эффекты → Переключатели без рестарта сервера (задача тикает каждый
 * игровой тик и сама решает, когда пора спавнить, по текущему значению
 * {@code interval-ticks} — так интервал меняется мгновенно).</p>
 */
public final class ParticleTrailTask extends BukkitRunnable {

    private final VoidQuirksPlugin plugin;
    private int elapsed = 0;

    public ParticleTrailTask(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        elapsed++;
        int interval = Math.max(1, plugin.getConfig().getInt("particle-trails.interval-ticks", 6));
        if (elapsed < interval) return;
        elapsed = 0;

        int count = Math.max(1, plugin.getConfig().getInt("particle-trails.count", 3));
        boolean adminOnly = plugin.getConfig().getBoolean("particle-trails.admin-only", false);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (adminOnly && !Perms.isAdmin(player)) continue;
            PlayerData data = plugin.storage().get(player.getUniqueId());
            if (data == null) continue;
            String trailId = data.particleTrail();
            if (trailId == null) continue;
            ParticleTrail trail = ParticleTrail.byId(trailId);
            if (trail == null) continue;
            Location at = player.getLocation().add(0, 0.15, 0);
            if (trail.color() != null) {
                player.getWorld().spawnParticle(trail.particle(), at, count, 0.3, 0.1, 0.3, 0,
                        new Particle.DustOptions(trail.color(), trail.dustSize()));
            } else {
                player.getWorld().spawnParticle(trail.particle(), at, count, 0.3, 0.1, 0.3, 0.01);
            }
        }
    }
}
