package me.darkz70.quirks.listener;

import java.util.EnumSet;
import java.util.Set;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.Quirk;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.ScanUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Причуда «Учёный» (пока только 1 уровень):
 * на льду — скорость+сила; со снежком в инвентаре все выстрелы из лука летят
 * снежками с уроном как у 2 стрел; в воде — грация дельфина+дыхание (и крафт
 * «Трезубец глубин», см. CraftListener.syncTridentRecipe); в аду — 1 урон
 * раз в 10 секунд.
 */
public final class ScientistListener implements Listener {

    private static final Set<Material> ICE_BLOCKS = EnumSet.of(
            Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE, Material.FROSTED_ICE);

    private final VoidQuirksPlugin plugin;

    public ScientistListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    private int level(Player player) {
        return plugin.quirks().levelOf(player, Quirk.SCIENTIST);
    }

    /** Периодика (из EffectsTask, ~2 сек): лёд, вода, ад. */
    public static void applyPassive(VoidQuirksPlugin plugin, Player player, int level) {
        if (level < 1 || player.isDead()) return;

        // лёд: скорость I + сила I
        Location feet = player.getLocation();
        World world = feet.getWorld();
        if (world != null) {
            Material underfoot = world.getBlockAt(feet.getBlockX(), feet.getBlockY() - 1, feet.getBlockZ()).getType();
            if (ICE_BLOCKS.contains(underfoot)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 100, 0, true, false, true));
            }
        }

        // вода: грация дельфина + подводное дыхание
        if (player.isInWater()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 300, 0, true, false, true));
            player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 100, 0, true, false, true));
        }

        // ад: 1 урон раз в 10 секунд
        if (world != null && world.getEnvironment() == World.Environment.NETHER
                && ScanUtil.tryUse(player.getUniqueId(), "scientist-nether-dmg", 10_000L)) {
            double damage = plugin.getConfig().getDouble("scientist.nether-damage", 1.0);
            player.damage(damage);
        }
    }

    /** Со снежком в инвентаре — все выстрелы из лука летят снежками (урон как 2 стрелы). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (level(player) < 1) return;
        if (!(event.getProjectile() instanceof AbstractArrow arrow)) return;
        if (!player.getInventory().contains(Material.SNOWBALL)) return;

        Vector velocity = arrow.getVelocity();
        Location spawnAt = arrow.getLocation();
        event.setCancelled(true);
        if (arrow.isValid()) arrow.remove();

        World world = spawnAt.getWorld();
        if (world == null) return;
        world.spawn(spawnAt, Snowball.class, snowball -> {
            snowball.setShooter(player);
            snowball.setVelocity(velocity);
            snowball.getPersistentDataContainer().set(Keys.scientistSnowball, PersistentDataType.BYTE, (byte) 1);
        });
    }

    /** Снежок-замена стрелы наносит фиксированный урон (как 2 стрелы), а не 0. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Entity proj = event.getEntity();
        if (!(proj instanceof Snowball snowball)) return;
        if (!snowball.getPersistentDataContainer().has(Keys.scientistSnowball, PersistentDataType.BYTE)) return;
        if (!(event.getHitEntity() instanceof LivingEntity target)) return;
        double damage = plugin.getConfig().getDouble("scientist.snowball-damage", 4.0);
        if (snowball.getShooter() instanceof Entity shooter) {
            target.damage(damage, shooter);
        } else {
            target.damage(damage);
        }
    }
}
