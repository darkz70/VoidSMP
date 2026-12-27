package me.darkz70.quirks.boss;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

/**
 * Персистентные точки призыва для /bossdemon setloc — переживают рестарт
 * сервера (как relic-blocks.yml/domes.yml). У каждого демона может быть своя
 * точка; плюс одна запасная точка «sequence» на случай, если для конкретного
 * демона точку ещё не поставили (тогда раунд стартует там).
 */
public final class BossSpawns {

    private final VoidQuirksPlugin plugin;
    private final File file;
    private final YamlConfiguration cfg;
    private final Map<BossKind, Location> perKind = new EnumMap<>(BossKind.class);
    private Location sequenceFallback;

    public BossSpawns(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "boss-spawns.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
        load();
    }

    private void load() {
        for (BossKind kind : BossKind.values()) {
            Location loc = readLocation("spawns." + kind.id);
            if (loc != null) perKind.put(kind, loc);
        }
        sequenceFallback = readLocation("sequence");
    }

    @Nullable
    private Location readLocation(String path) {
        if (!cfg.contains(path + ".world")) return null;
        String worldName = cfg.getString(path + ".world");
        World world = worldName != null ? Bukkit.getWorld(worldName) : null;
        if (world == null) return null;
        double x = cfg.getDouble(path + ".x");
        double y = cfg.getDouble(path + ".y");
        double z = cfg.getDouble(path + ".z");
        float yaw = (float) cfg.getDouble(path + ".yaw");
        float pitch = (float) cfg.getDouble(path + ".pitch");
        return new Location(world, x, y, z, yaw, pitch);
    }

    private void writeLocation(String path, Location loc) {
        cfg.set(path + ".world", loc.getWorld().getName());
        cfg.set(path + ".x", loc.getX());
        cfg.set(path + ".y", loc.getY());
        cfg.set(path + ".z", loc.getZ());
        cfg.set(path + ".yaw", (double) loc.getYaw());
        cfg.set(path + ".pitch", (double) loc.getPitch());
    }

    private void persist() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Не смог сохранить boss-spawns.yml", e);
        }
    }

    public void setSpawn(BossKind kind, Location loc) {
        perKind.put(kind, loc.clone());
        writeLocation("spawns." + kind.id, loc);
        persist();
    }

    public void setSequenceFallback(Location loc) {
        sequenceFallback = loc.clone();
        writeLocation("sequence", loc);
        persist();
    }

    /** Точка для конкретного демона → иначе общая запасная «sequence» → иначе null. */
    @Nullable
    public Location resolve(BossKind kind) {
        Location own = perKind.get(kind);
        if (own != null) return own.clone();
        return sequenceFallback != null ? sequenceFallback.clone() : null;
    }

    @Nullable
    public Location ownSpawn(BossKind kind) {
        return perKind.get(kind);
    }

    @Nullable
    public Location sequenceFallback() {
        return sequenceFallback;
    }
}
