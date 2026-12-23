package me.darkz70.quirks.boss;

import org.bukkit.scheduler.BukkitRunnable;

/** Тикает активные бои с демонами раз в секунду: способности, боссбар, автодеспавн. */
public final class BossTask extends BukkitRunnable {

    private final BossManager manager;

    public BossTask(BossManager manager) {
        this.manager = manager;
    }

    @Override
    public void run() {
        manager.tick();
    }
}
