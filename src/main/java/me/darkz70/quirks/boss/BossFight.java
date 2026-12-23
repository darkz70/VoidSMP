package me.darkz70.quirks.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Активный бой с одним боссом: сущность + боссбар + состояние фаз/способностей.
 * Живёт, пока жив {@link #entity}; {@link BossManager} тикает все активные фаиты.
 */
public final class BossFight {

    public final BossKind kind;
    public final LivingEntity entity;
    public final BossBar bar;
    public final Location spawnPoint;
    public final List<UUID> minions = new ArrayList<>();

    /** Момент (millis), когда можно сыграть следующую способность. */
    public long nextAbilityAt;
    /** true — уже вошёл в фазу ярости (<=40% ХП): баф скорости/урона + чаще способности. */
    public boolean raging = false;
    /** Счётчик тиков, когда рядом не было ни одного игрока — для автодеспавна «брошенного» босса. */
    public int ticksAbandoned = 0;
    /** millis — до какого момента Люцифер отражает часть входящего урона (своя способность). */
    public long reflectUntil = 0;

    public BossFight(BossKind kind, LivingEntity entity, BossBar bar) {
        this.kind = kind;
        this.entity = entity;
        this.bar = bar;
        this.spawnPoint = entity.getLocation();
        this.nextAbilityAt = System.currentTimeMillis() + 4000;
    }

    public double healthFraction() {
        var attr = entity.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double max = attr != null ? attr.getValue() : kind.maxHealth;
        return Math.max(0.0, Math.min(1.0, entity.getHealth() / max));
    }

    public BossBar.Color barColor() {
        return switch (kind.tier % 6) {
            case 0 -> BossBar.Color.PURPLE;
            case 1 -> BossBar.Color.RED;
            case 2 -> BossBar.Color.YELLOW;
            case 3 -> BossBar.Color.GREEN;
            case 4 -> BossBar.Color.PINK;
            default -> BossBar.Color.BLUE;
        };
    }

    public NamedTextColor nameColor() {
        return switch (kind) {
            case ASHER -> NamedTextColor.LIGHT_PURPLE;
            case ANOMIA -> NamedTextColor.DARK_PURPLE;
            case GULLA -> NamedTextColor.GOLD;
            case RAGIEL -> NamedTextColor.RED;
            case MAMON -> NamedTextColor.YELLOW;
            case ERIS -> NamedTextColor.LIGHT_PURPLE;
            case STAGNIS -> NamedTextColor.DARK_GREEN;
            case LUCIFER -> NamedTextColor.GOLD;
            case MORTE -> NamedTextColor.DARK_GRAY;
        };
    }

    /** Ближайший онлайн-игрок (та же вселенная) в радиусе — для прицельных способностей. */
    public Player nearestPlayer(double radius) {
        Player best = null;
        double bestDist = radius * radius;
        for (Player p : entity.getWorld().getPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR || p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            double d = p.getLocation().distanceSquared(entity.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    public List<Player> playersInRadius(double radius) {
        List<Player> list = new ArrayList<>();
        double r2 = radius * radius;
        for (Player p : entity.getWorld().getPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR || p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            if (p.getLocation().distanceSquared(entity.getLocation()) <= r2) list.add(p);
        }
        return list;
    }
}
