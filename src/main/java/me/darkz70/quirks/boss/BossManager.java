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
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Контроллер боёв с 9 демонами-грехами (Item 19). Порядок прохождения фиксирован
 * требованием: последний — Морте (Смерть), предпоследний — Люцифер (Гордыня);
 * порядок первых семи задаётся {@link #DEFAULT_ORDER} (совпадает с тиром) и может
 * быть переопределён командой {@code /bossdemon order <id...>}.
 *
 * <p>Внешность (Item 19, после отказа игрока от Husk/Drowned-скинов — «какой нахуй
 * зомби»): каждый бой — это ДВЕ сущности. {@link BossFight#entity} — невидимый,
 * немой моб-носитель ({@link BossKind#carrierType()}, иллагер, никогда не Zombie-
 * семейство), который только даёт хитбокс/ИИ/пути и принимает весь боевой урон.
 * {@link BossFight#rig} — отдельная ItemDisplay-сущность с полностью кастомной
 * 3D-моделью (models/item/demon_body_{common,morte}.json, та же техника, что у
 * void_saber_*, текстуры — присланные игроком Морте.png/осталные.png), которая
 * едет верхом на носителе; {@link #tickVisuals()} каждые пару тиков поворачивает
 * её к цели и проигрывает простые анимации (ходьба/атака/попадание/смерть).
 * Игрок никогда не видит и не слышит настоящего моба — только кастомную модель.
 * Обычные дикие иллагеры (патрули разбойников и т.д.) этим не подавляются —
 * в отличие от Husk/Drowned их ванильный вид никак не путается с демонами.</p>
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
        this.rigYOffset = (float) plugin.getConfig().getDouble("bossdemon.rig-y-offset", -1.0);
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

        // Носитель (Item 19, после отказа от Husk/Drowned): невидимый, немой иллагер —
        // только хитбокс/ИИ/пути/урон, игрок его никогда не видит и не слышит.
        LivingEntity entity = (LivingEntity) world.spawnEntity(at, kind.carrierType());
        entity.setInvisible(true);
        entity.setSilent(true);
        entity.setRemoveWhenFarAway(false);
        entity.setCanPickupItems(false);
        // Остальные 8 демонов — без имени носителя вообще (в F3/логах — обычный
        // безымянный моб). Только у Морте носитель назван: это тот самый секрет
        // («он сильнее Люцифера») — реального игрока darkz42i он не изображает,
        // просто табличка над головой намекает на личность под маской.
        if (kind == BossKind.MORTE) {
            entity.customName(Component.text("darkz42i", NamedTextColor.DARK_GRAY));
            entity.setCustomNameVisible(true);
        }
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

        ItemDisplay rig = spawnRig(world, at, kind);
        entity.addPassenger(rig);

        BossBar bar = BossBar.bossBar(Component.text(kind.fullName(), kind.tier == 9 ? NamedTextColor.DARK_GRAY : NamedTextColor.GOLD),
                1.0f, barColorFor(kind), BossBar.Overlay.NOTCHED_10);
        BossFight fight = new BossFight(kind, entity, rig, bar);
        active.put(entity.getUniqueId(), fight);

        for (Player p : world.getPlayers()) {
            if (p.getGameMode() != GameMode.SPECTATOR) p.showBossBar(bar);
        }
        world.spawnParticle(Particle.SOUL, at.clone().add(0, 1, 0), 40, 1, 1, 1, 0.05);
        world.playSound(at, Sound.ENTITY_WITHER_SPAWN, 1f, 0.8f);
        return fight;
    }

    /**
     * Видимое тело демона: ItemDisplay с кастомной 3D-моделью (не завязана ни на
     * один ваниллячий моб-рендер, см. models/item/demon_body_*.json). Едет верхом
     * на невидимом носителе — {@link #tickVisuals()} каждые пару тиков правит её
     * поворот/позу, раз в секунд {@link #tick()} ничего про неё не знает.
     */
    private ItemDisplay spawnRig(World world, Location at, BossKind kind) {
        ItemDisplay rig = world.spawn(at, ItemDisplay.class, d -> {
            ItemStack stack = new ItemStack(Material.PAPER);
            ItemMeta meta = stack.getItemMeta();
            meta.setItemModel(NamespacedKey.minecraft("item/" + kind.bodyModelKey()));
            stack.setItemMeta(meta);
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.FIXED);
            d.setInterpolationDuration(3);
            d.setInterpolationDelay(0);
            d.setPersistent(false);
            d.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(1f, 1f, 1f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)));
        });
        rig.getPersistentDataContainer().set(Keys.bossKind, PersistentDataType.STRING, kind.id);
        return rig;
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
        playDeathAnimation(fight);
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
     * Короткая анимация смерти кастомного рига (Item 19): риг "схлопывается"
     * (масштаб к 0) под партиклы темы демона, затем удаляется сам. Длится ~0.5 сек,
     * не блокирует остальную логику despawn()/onBossDeath().
     */
    private void playDeathAnimation(BossFight fight) {
        if (fight.rig == null || !fight.rig.isValid()) return;
        Location base = fight.rig.getLocation();
        World world = base.getWorld();
        if (world != null) {
            world.spawnParticle(fight.kind.theme, base.clone().add(0, 1, 0), 30, 0.6, 0.9, 0.6, 0.05);
            world.spawnParticle(Particle.SMOKE, base.clone().add(0, 1, 0), 20, 0.5, 0.8, 0.5, 0.02);
        }
        new org.bukkit.scheduler.BukkitRunnable() {
            int t = 0;
            final int total = 10;

            @Override
            public void run() {
                t++;
                if (!fight.rig.isValid()) {
                    cancel();
                    return;
                }
                float s = Math.max(0f, 1f - (float) t / total);
                Transformation cur = fight.rig.getTransformation();
                fight.rig.setTransformation(new Transformation(cur.getTranslation(), cur.getLeftRotation(),
                        new Vector3f(s, s, s), cur.getRightRotation()));
                if (world != null && t % 2 == 0) {
                    world.spawnParticle(Particle.SMOKE, fight.rig.getLocation().add(0, 1, 0), 3, 0.25, 0.25, 0.25, 0.01);
                }
                if (t >= total) {
                    fight.rig.remove();
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossDamaged(EntityDamageByEntityEvent event) {
        BossFight fight = active.get(event.getEntity().getUniqueId());
        if (fight == null) return;
        fight.hitFlashUntil = System.currentTimeMillis() + 150;
        if (fight.reflectUntil > System.currentTimeMillis() && event.getDamager() instanceof Player damager) {
            double reflected = event.getFinalDamage() * 0.5;
            event.setDamage(event.getDamage() * 0.5);
            damager.damage(reflected, fight.entity);
        }
    }

    /** Любое попадание носителя демона по кому-либо — короткий рывок-анимация атаки на риге. */
    @EventHandler(ignoreCancelled = true)
    public void onBossAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof LivingEntity attacker)) return;
        BossFight fight = active.get(attacker.getUniqueId());
        if (fight == null) return;
        fight.attackPulseUntil = System.currentTimeMillis() + 300;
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
            playDeathAnimation(fight);
            at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0, 1, 0), 60, 1, 1, 1, 0.2);
            Bukkit.broadcast(Component.text("☠ " + fight.kind.fullName() + " повержен!", NamedTextColor.GREEN));
            if (sequenceRunning) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> advanceSequence(at), 100L);
            }
        }
    }

    // ---------- «остановка времени» Морте (Item 19) ----------

    /** Замораживает игрока на {@code durationMillis}: не двигается, не ломает/ставит/ест — но УРОН по нему НЕ блокируется. */
    public void freezeTime(BossFight fight, Player player, long durationMillis) {
        fight.timeFrozenUntil.put(player.getUniqueId(), System.currentTimeMillis() + durationMillis);
    }

    private boolean isFrozenByAnyBoss(UUID playerId) {
        if (active.isEmpty()) return false;
        for (BossFight fight : active.values()) {
            if (fight.isTimeFrozen(playerId)) return true;
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTimeFreezeMove(PlayerMoveEvent event) {
        if (active.isEmpty()) return;
        Player p = event.getPlayer();
        if (!isFrozenByAnyBoss(p.getUniqueId())) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) return;
        Location locked = from.clone();
        locked.setYaw(to.getYaw());
        locked.setPitch(to.getPitch());
        event.setTo(locked);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTimeFreezeBreak(BlockBreakEvent event) {
        if (isFrozenByAnyBoss(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTimeFreezePlace(BlockPlaceEvent event) {
        if (isFrozenByAnyBoss(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTimeFreezeInteract(PlayerInteractEvent event) {
        if (isFrozenByAnyBoss(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTimeFreezeConsume(PlayerItemConsumeEvent event) {
        if (isFrozenByAnyBoss(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    /** Замороженный временем не может сам никого атаковать (но получать урон — может). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTimeFreezeDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker && isFrozenByAnyBoss(attacker.getUniqueId())) {
            event.setCancelled(true);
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

    // ---------- визуальный риг (Item 19) — тикается чаще, каждые ~2 тика ----------

    /**
     * ItemDisplay центрируется на (8,8,8) своей модели (см. models/item/demon_body_*.json,
     * фигура высотой 32 юнита = 2 блока) — без сдвига она "утоплена" в землю на 1 блок.
     * Подобрано предположением, а не живым тестом в игре — поэтому вынесено в
     * конфиг ({@code bossdemon.rig-y-offset}) и доступно для правки на лету командой
     * {@code /bossdemon rigoffset <число>} без пересборки плагина: если демон окажется
     * в земле по пояс/парит над ней — админ поправит значение прямо на сервере, новое
     * значение сразу же подхватят все активные риги (и переживёт рестарт).
     */
    private float rigYOffset = -1.0f;

    public float rigYOffset() {
        return rigYOffset;
    }

    /** Правит вертикальное смещение рига на лету и сохраняет в config.yml (переживает рестарт). */
    public void setRigYOffset(float value) {
        this.rigYOffset = value;
        plugin.getConfig().set("bossdemon.rig-y-offset", (double) value);
        plugin.saveConfig();
    }

    public void tickVisuals() {
        if (active.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (BossFight fight : List.copyOf(active.values())) {
            if (!fight.entity.isValid() || fight.rig == null || !fight.rig.isValid()) continue;
            updateRig(fight, now);
        }
    }

    /**
     * Поворачивает риг туда же, куда смотрит невидимый носитель, и проигрывает лёгкие
     * анимации: покачивание при ходьбе (вертикальный боб), лёгкое "дрожание" поворота
     * при получении урона и кратковременное раздутие при ударе. Намеренно использует
     * только Y-смещение и равномерный масштаб — они не зависят от порядка применения
     * компонентов Transformation, поэтому корректны независимо от точной семантики API.
     */
    private void updateRig(BossFight fight, long now) {
        float yaw = fight.entity.getLocation().getYaw();
        float baseAngle = (float) Math.toRadians(180.0 - yaw);

        boolean moving = fight.entity.getVelocity().lengthSquared() > 0.0025;
        if (moving) {
            fight.walkPhase += 0.5;
        } else {
            fight.walkPhase = 0.0;
        }
        float bobY = moving ? (float) (Math.abs(Math.sin(fight.walkPhase)) * 0.08) : 0f;

        boolean hit = now < fight.hitFlashUntil;
        float wobble = hit ? (float) Math.toRadians((Math.random() - 0.5) * 10.0) : 0f;

        boolean attacking = now < fight.attackPulseUntil;
        float pulse = attacking ? 1.12f : 1.0f;
        float scale = ((fight.kind == BossKind.LUCIFER || fight.kind == BossKind.MORTE) ? 1.15f : 1.0f) * pulse;

        Vector3f translation = new Vector3f(0f, rigYOffset + bobY, 0f);
        Vector3f scaleVec = new Vector3f(scale, scale, scale);
        AxisAngle4f leftRotation = new AxisAngle4f(baseAngle + wobble, 0f, 1f, 0f);

        fight.rig.setTransformation(new Transformation(translation, leftRotation, scaleVec, new AxisAngle4f(0f, 0f, 1f, 0f)));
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
