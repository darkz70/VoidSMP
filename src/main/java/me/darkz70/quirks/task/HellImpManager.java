package me.darkz70.quirks.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.HellImp;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.PiglinBrute;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * Управляет «чертиками» (см. {@link HellImp}): спавн по команде ({@code /quirk imp}),
 * гарантированный фиксированный урон+поджиг+откидывание от «адских вил» (и в ближнем
 * бою, и у METATEL-брошенных трезубцев), периодические броски вил у вида THROWER
 * (возвращаются к хозяину за счёт чар Верности — см. {@link HellImp#pitchfork}),
 * и очистка дропа/меток при смерти.
 */
public final class HellImpManager implements Listener {

    private static final double THROW_RANGE = 16.0;
    private static final long THROW_COOLDOWN_MS = 4500L;

    private final VoidQuirksPlugin plugin;
    private final Map<UUID, Long> nextThrowAt = new HashMap<>();
    private final Map<UUID, UUID> activeTrident = new HashMap<>();

    public HellImpManager(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 40L);
    }

    /** Админ-спавн: чертик заданного вида в точке. */
    public PiglinBrute spawn(Location at, HellImp.Kind kind) {
        return HellImp.spawn(at, kind);
    }

    /** Убивает всех чертиков во всех мирах (и их брошенные вилы) — для /quirk imp purge. */
    public int purgeAll() {
        int killed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (PiglinBrute imp : world.getEntitiesByClass(PiglinBrute.class)) {
                if (!HellImp.isImp(imp)) continue;
                removeActiveTrident(imp.getUniqueId());
                nextThrowAt.remove(imp.getUniqueId());
                imp.remove();
                killed++;
            }
            for (Trident trident : world.getEntitiesByClass(Trident.class)) {
                if (trident.getPersistentDataContainer().has(Keys.hellImpOwner, PersistentDataType.STRING)) {
                    trident.remove();
                }
            }
        }
        return killed;
    }

    // ---------- бросок вил у METATEL (тикается раз в 2 сек) ----------

    private void tick() {
        for (World world : Bukkit.getWorlds()) {
            for (PiglinBrute imp : world.getEntitiesByClass(PiglinBrute.class)) {
                if (HellImp.kindOf(imp) != HellImp.Kind.THROWER) continue;
                if (!imp.isValid() || imp.isDead()) continue;
                long now = System.currentTimeMillis();
                Long next = nextThrowAt.get(imp.getUniqueId());
                if (next != null && now < next) continue;
                Player target = nearestPlayer(imp, THROW_RANGE);
                if (target == null || !imp.hasLineOfSight(target)) continue;
                throwPitchfork(imp, target);
                nextThrowAt.put(imp.getUniqueId(), now + THROW_COOLDOWN_MS);
            }
        }
    }

    private Player nearestPlayer(LivingEntity from, double radius) {
        Player best = null;
        double bestDist = radius * radius;
        for (Player p : from.getWorld().getPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR || p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            double d = p.getLocation().distanceSquared(from.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    private void throwPitchfork(PiglinBrute imp, Player target) {
        removeActiveTrident(imp.getUniqueId());
        World world = imp.getWorld();
        Location from = imp.getEyeLocation();
        Trident trident = world.spawn(from, Trident.class);
        trident.setItemStack(HellImp.pitchfork(true));
        trident.setLoyaltyLevel(3); // гарантируем возврат к хозяину независимо от чтения чар предмета
        trident.setDamage(HellImp.PITCHFORK_DAMAGE);
        trident.setShooter(imp);
        trident.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        trident.getPersistentDataContainer().set(Keys.hellImpOwner, PersistentDataType.STRING, imp.getUniqueId().toString());
        Vector dir = target.getEyeLocation().toVector().subtract(from.toVector()).normalize();
        trident.setVelocity(dir.multiply(1.8));
        world.playSound(from, Sound.ITEM_TRIDENT_THROW, 1f, 0.8f);
        world.spawnParticle(Particle.FLAME, from, 12, 0.2, 0.2, 0.2, 0.02);
        activeTrident.put(imp.getUniqueId(), trident.getUniqueId());

        // подстраховка: если трезубец по какой-то причине не вернётся (хозяин умер,
        // застрял и т.п.) — не оставляем мусор в мире навсегда
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (trident.isValid() && !trident.isDead()) trident.remove();
            activeTrident.remove(imp.getUniqueId(), trident.getUniqueId());
        }, 15L * 20L);
    }

    private void removeActiveTrident(UUID impId) {
        UUID tridentId = activeTrident.remove(impId);
        if (tridentId == null) return;
        Entity entity = Bukkit.getEntity(tridentId);
        if (entity != null) entity.remove();
    }

    // ---------- урон: фикс. 11 + поджиг + откидывание, и в ближнем бою, и брошенными вилами ----------

    @EventHandler(ignoreCancelled = true)
    public void onImpHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        LivingEntity attacker = resolveImpAttacker(event);
        if (attacker == null) return;
        event.setDamage(HellImp.PITCHFORK_DAMAGE);
        victim.setFireTicks(Math.max(victim.getFireTicks(), HellImp.IGNITE_TICKS));
        Vector dir = victim.getLocation().toVector().subtract(attacker.getLocation().toVector());
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir = dir.normalize().setY(0.35).multiply(HellImp.KNOCKBACK_POWER);
        victim.setVelocity(victim.getVelocity().add(dir));
    }

    /** Ближний удар — сам чертик; бросок вил — трезубец, хозяин которого чертик. */
    private LivingEntity resolveImpAttacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof PiglinBrute imp && HellImp.isImp(imp)) {
            return imp;
        }
        if (event.getDamager() instanceof Trident trident
                && trident.getPersistentDataContainer().has(Keys.hellImpOwner, PersistentDataType.STRING)
                && trident.getShooter() instanceof LivingEntity shooter
                && HellImp.isImp(shooter)) {
            return shooter;
        }
        return null;
    }

    // ---------- смерть: без дропа, чистим метки ----------

    @EventHandler
    public void onImpDeath(EntityDeathEvent event) {
        if (!HellImp.isImp(event.getEntity())) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        removeActiveTrident(event.getEntity().getUniqueId());
        nextThrowAt.remove(event.getEntity().getUniqueId());
    }
}
