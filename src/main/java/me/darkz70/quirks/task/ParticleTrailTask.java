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
 * Косметические трейлы частиц — спавнит выбранную частицу под ногами у ТЕХ
 * онлайн-игроков, кому трейл был выдан. По заявке Лёши трейл больше НЕ
 * самовыбор любого игрока и НЕ глобальный «все / только админы» тумблер — это
 * косметическая награда, которую админ выдаёт поштучно конкретному игроку
 * (/gaid → Эффекты → «✦ Трейлы» → выбрать игрока в списке). Эта задача просто
 * проигрывает частицы тем, у кого {@link PlayerData#particleTrail()} не null —
 * сама выдача/снятие полностью управляется из GaidFx, здесь никакой проверки
 * прав нет и не нужно.
 *
 * <p>#1 бэклога: частота (раз в сколько тиков) и количество частиц за раз —
 * НЕ хардкод, а живые настройки {@code particle-trails.*} в config.yml,
 * редактируемые кнопками в /gaid → Эффекты → Переключатели без рестарта
 * сервера (задача тикает каждый игровой тик и сама решает, когда пора
 * спавнить, по текущему значению {@code interval-ticks} — так интервал
 * меняется мгновенно).</p>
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

        for (Player player : Bukkit.getOnlinePlayers()) {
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
