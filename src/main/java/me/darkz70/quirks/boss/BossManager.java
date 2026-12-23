package me.darkz70.quirks.boss;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Perms;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Контроллер боёв с 9 демонами-грехами (Item 19). Порядок прохождения фиксирован
 * требованием: последний — Морте (Смерть), предпоследний — Люцифер (Гордыня);
 * порядок первых семи задаётся {@link #DEFAULT_ORDER} (совпадает с тиром) и может
 * быть переопределён командой {@code /bossdemon order <id...>}.
 *
 * <p>Скины (Item 19): Морте — уникальный присланный скин на базе {@code Drowned}
 * (resourcepack/assets/minecraft/textures/entity/zombie/drowned.png), остальные
 * восемь — общий «чёрный» скин на базе {@code Husk} (.../husk.png). См.
 * {@link BossKind#baseType()}. Оба типа — подынтерфейсы {@link Zombie}, поэтому
 * вся боевая логика ниже работает одинаково для всех девяти. Чтобы не путать
 * демонов с обычными хасками/утопленниками, их натуральный спавн подавляется
 * (см. {@code bossdemon.suppress-natural-husk-drowned} в config.yml).</p>
 */
public final class BossManager implements Listener {

    public static final List<BossKind> DEFAULT_ORDER = List.of(
            BossKind.ASHER, BossKind.ANOMIA, BossKind.GULLA, BossKind.RAGIEL,
            BossKind.MAMON, BossKind.ERIS, BossKind.STAGNIS,
            BossKind.LUCIFER, BossKind.MORTE);

    private final VoidQuirksPlugin plugin;
    private final Map<UUID, BossFight> active = new ConcurrentHashMap<>();
    private final BossSpawns spawns;
    private List<BossKind> sequence = new ArrayList<>(DEFAULT_ORDER);
    private int sequenceIndex = -1;
    private boolean sequenceRunning = false;
    private Location sequenceFallback;

    public BossManager(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        this.spawns = new BossSpawns(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public BossSpawns spawns() {
        return spawns;
    }

    /** Точка призыва для демона: своя сохранённая → общая «sequence» → явно переданная запасная. */
    public Location resolveSpawn(BossKind kind, Location fallback) {
        Location saved = spawns.resolve(kind);
        return saved != null ? saved : fallback;
    }

    public Map<UUID, BossFight> active() {
        return active;
    }

    public List<BossKind> sequence() {
        return sequence;
    }

    public boolean isSequenceRunning() {
        return sequenceRunning;
    }

    /** Переопределяет порядок первых демонов; хвост (Люцифер, затем Морте) всегда дописывается принудительно. */
    public boolean setCustomOrder(List<BossKind> firstSeven) {
        EnumSet<BossKind> given = EnumSet.copyOf(firstSeven);
        if (given.contains(BossKind.LUCIFER) || given.contains(BossKind.MORTE)) return false;
        if (given.size() != 7) return false;
        List<BossKind> order = new ArrayList<>(firstSeven);
        order.add(BossKind.LUCIFER);
        order.add(BossKind.MORTE);
        this.sequence = order;
        return true;
    }

    // ---------- управление последовательностью ----------

    public void startSequence(Location fallback) {
        sequence = sequence.isEmpty() ? new ArrayList<>(DEFAULT_ORDER) : sequence;
        sequenceIndex = -1;
        sequenceRunning = true;
        sequenceFallback = fallback;
        advanceSequence(fallback);
    }

    public void stopSequence() {
        sequenceRunning = false;
        sequenceIndex = -1;
    }

    /**
     * Вызывается после победы над текущим боссом раунда (или вручную /bossdemon sequence next).
     * Место призыва: своя сохранённая точка демона (/bossdemon setloc <id>) → общая запасная
     * «sequence» (/bossdemon setloc sequence) → место, переданное вызывающим (обычно — где
     * стоит админ в момент команды).
     */
    public void advanceSequence(Location fallback) {
        if (!sequenceRunning) return;
        if (fallback != null) sequenceFallback = fallback;
        sequenceIndex++;
        if (sequenceIndex >= sequence.size()) {
            sequenceRunning = false;
            Bukkit.broadcast(Component.text("☠ Все девять демонов повержены. Испытание завершено.", NamedTextColor.DARK_RED));
            return;
        }
        BossKind kind = sequence.get(sequenceIndex);
        Location spawnAt = resolveSpawn(kind, sequenceFallback);
        if (spawnAt == null) {
            sequenceRunning = false;
            Bukkit.broadcast(Component.text("☠ Не задана точка призыва для " + kind.fullName()
                    + " — поставь /bossdemon setloc " + kind.id + " (или setloc sequence).", NamedTextColor.RED));
            return;
        }
        Bukkit.broadcast(Component.text("☠ Раунд " + (sequenceIndex + 1) + "/9: " + kind.fullName() + " выходит на арену!",
                NamedTextColor.DARK_RED));
        spawn(kind, spawnAt);
    }

    // ---------- спавн/оформление ----------

    public BossFight spawn(BossKind kind, Location at) {
        World world = at.getWorld();
        if (world == null) return null;
        // Скин демона (Item 19): Морте — Drowned (entity/zombie/drowned.png), остальные восемь
        // делят общий «чёрный» скин на Husk (entity/zombie/husk.png) — обе текстуры лежат в
        // resourcepack/, оба типа — подынтерфейсы Zombie, поэтому вся логика ниже не меняется.
        Zombie entity;
        if (kind == BossKind.MORTE) {
            entity = world.spawn(at, org.bukkit.entity.Drowned.class);
        } else {
            entity = world.spawn(at, org.bukkit.entity.Husk.class);
        }
        entity.setAdult();
        entity.setShouldBurnInDay(false);
        entity.setCanPickupItems(false);
        entity.setRemoveWhenFarAway(false);
        entity.setSilent(true);
        entity.customName(Component.text(kind.fullName(), NamedTextColor.DARK_RED));
        entity.setCustomNameVisible(true);
        entity.getPersistentDataContainer().set(Keys.bossKind, PersistentDataType.STRING, kind.id);
        entity.getPersistentDataContainer().set(Keys.noLoot, PersistentDataType.BYTE, (byte) 1);

        AttributeInstance maxHp = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(kind.maxHealth);
        entity.setHealth(kind.maxHealth);
        AttributeInstance dmg = entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(kind.attackDamage);
        AttributeInstance speed = entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * kind.speedMultiplier);
        AttributeInstance scale = entity.getAttribute(Attribute.SCALE);
        if (scale != null) scale.setBaseValue(1.6);
        AttributeInstance knockRes = entity.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (knockRes != null) knockRes.setBaseValue(0.4);

        BossBar bar = BossBar.bossBar(Component.text(kind.fullName(), kind.tier == 9 ? NamedTextColor.DARK_GRAY : NamedTextColor.GOLD),
                1.0f, barColorFor(kind), BossBar.Overlay.NOTCHED_10);
        BossFight fight = new BossFight(kind, entity, bar);
        active.put(entity.getUniqueId(), fight);

        for (Player p : world.getPlayers()) {
            if (p.getGameMode() != GameMode.SPECTATOR) p.showBossBar(bar);
        }
        world.spawnParticle(Particle.SOUL, at.clone().add(0, 1, 0), 40, 1, 1, 1, 0.05);
        world.playSound(at, Sound.ENTITY_WITHER_SPAWN, 1f, 0.8f);
        return fight;
    }

    private BossBar.Color barColorFor(BossKind kind) {
        return switch (kind.tier % 6) {
            case 0 -> BossBar.Color.PURPLE;
            case 1 -> BossBar.Color.RED;
            case 2 -> BossBar.Color.YELLOW;
            case 3 -> BossBar.Color.GREEN;
            case 4 -> BossBar.Color.PINK;
            default -> BossBar.Color.BLUE;
        };
    }

    // ---------- завершение боя ----------

    public void despawn(BossFight fight, boolean victory) {
        Location at = fight.entity.getLocation();
        active.remove(fight.entity.getUniqueId());
        for (Player viewer : Bukkit.getOnlinePlayers()) viewer.hideBossBar(fight.bar);
        for (UUID minionId : fight.minions) {
            var minion = Bukkit.getEntity(minionId);
            if (minion != null) minion.remove();
        }
        if (fight.entity.isValid()) fight.entity.remove();
        if (victory) {
            at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0, 1, 0), 60, 1, 1, 1, 0.2);
            at.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_DEATH, 1f, 1.2f);
            Bukkit.broadcast(Component.text("☠ " + fight.kind.fullName() + " повержен!", NamedTextColor.GREEN));
            if (sequenceRunning) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> advanceSequence(at), 100L);
            }
        }
    }

    /**
     * Husk/Drowned переиспользованы как «тела» демонов (см. класс-javadoc), поэтому
     * их обычный дикий спавн (пустыни/вода) по умолчанию отключён — иначе рядовые
     * мобы на сервере тоже будут выглядеть как демоны. Переключается в config.yml
     * ({@code bossdemon.suppress-natural-husk-drowned: false}, если это не нужно).
     */
    @EventHandler(ignoreCancelled = true)
    public void onNaturalHuskOrDrowned(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        if (!plugin.getConfig().getBoolean("bossdemon.suppress-natural-husk-drowned", true)) return;
        var type = event.getEntityType();
        if (type == org.bukkit.entity.EntityType.HUSK || type == org.bukkit.entity.EntityType.DROWNED) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossDamaged(EntityDamageByEntityEvent event) {
        BossFight fight = active.get(event.getEntity().getUniqueId());
        if (fight == null) return;
        if (fight.reflectUntil > System.currentTimeMillis() && event.getDamager() instanceof Player damager) {
            double reflected = event.getFinalDamage() * 0.5;
            event.setDamage(event.getDamage() * 0.5);
            damager.damage(reflected, fight.entity);
        }
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        BossFight fight = active.get(event.getEntity().getUniqueId());
        if (fight != null) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            active.remove(fight.entity.getUniqueId());
            for (Player viewer : Bukkit.getOnlinePlayers()) viewer.hideBossBar(fight.bar);
            for (UUID minionId : fight.minions) {
                var minion = Bukkit.getEntity(minionId);
                if (minion != null) minion.remove();
            }
            Location at = fight.entity.getLocation();
            at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0, 1, 0), 60, 1, 1, 1, 0.2);
            Bukkit.broadcast(Component.text("☠ " + fight.kind.fullName() + " повержен!", NamedTextColor.GREEN));
            if (sequenceRunning) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> advanceSequence(at), 100L);
            }
        }
    }

    /** Чистит флаги noLoot/марку хозяина у миньонов, если тех всё же "обычно" убили — дроп не нужен. */
    @EventHandler
    public void onMinionDeath(EntityDeathEvent event) {
        if (event.getEntity().getPersistentDataContainer().has(Keys.bossMinionOwner, PersistentDataType.STRING)) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    // ---------- тик способностей (вызывается BossTask раз в секунду) ----------

    public void tick() {
        if (active.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (BossFight fight : List.copyOf(active.values())) {
            if (!fight.entity.isValid() || fight.entity.isDead()) {
                despawn(fight, false);
                continue;
            }
            List<Player> nearby = fight.playersInRadius(48);
            if (nearby.isEmpty()) {
                fight.ticksAbandoned++;
                if (fight.ticksAbandoned > 180) { // ~3 минуты без игроков рядом — деспавн
                    despawn(fight, false);
                }
                continue;
            }
            fight.ticksAbandoned = 0;
            for (Player p : nearby) {
                if (p.getGameMode() != GameMode.SPECTATOR) p.showBossBar(fight.bar);
            }
            fight.bar.name(Component.text(fight.kind.fullName() + "  " + Math.round(fight.healthFraction() * 100) + "%",
                    fight.nameColor()));
            fight.bar.progress((float) fight.healthFraction());

            boolean shouldRage = fight.healthFraction() <= 0.4;
            if (shouldRage && !fight.raging) {
                fight.raging = true;
                applyRage(fight);
            }

            boolean ultimateReady = fight.healthFraction() <= 0.25
                    && (fight.kind == BossKind.LUCIFER || fight.kind == BossKind.MORTE);

            if (now >= fight.nextAbilityAt) {
                List<BossAbility> kit = BossAbilities.kitOf(fight.kind);
                if (ultimateReady && BossAbilities.ultimateOf(fight.kind) != null
                        && Math.random() < 0.35) {
                    BossAbilities.ultimateOf(fight.kind).run(plugin, fight);
                } else if (!kit.isEmpty()) {
                    BossAbility ability = kit.get((int) (Math.random() * kit.size()));
                    ability.run(plugin, fight);
                }
                long cooldown = fight.raging ? 2200 : 3800;
                fight.nextAbilityAt = now + cooldown;
            }
        }
    }

    private void applyRage(BossFight fight) {
        AttributeInstance speed = fight.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * 1.3);
        AttributeInstance dmg = fight.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * 1.2);
        fight.entity.getWorld().spawnParticle(fight.kind.theme, fight.entity.getLocation().add(0, 1, 0), 40, 1, 1, 1, 0.1);
        for (Player p : fight.playersInRadius(40)) {
            p.sendMessage(Component.text("☠ " + fight.kind.shortName + " впадает в ярость!", NamedTextColor.RED));
        }
    }

    public void forceKillAll() {
        for (BossFight fight : List.copyOf(active.values())) {
            despawn(fight, false);
        }
        sequenceRunning = false;
    }

    public boolean isAdminAllowed(org.bukkit.command.CommandSender sender) {
        return Perms.isAdmin(sender);
    }
}
