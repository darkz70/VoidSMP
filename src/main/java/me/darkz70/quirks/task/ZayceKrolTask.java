package me.darkz70.quirks.task;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.Quirk;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.ZayceKrol;
import me.darkz70.quirks.mob.ZayceKrol.Role;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

/**
 * Движок зайцекролов (каждые 10 сек + раз в час):
 * фермер пашет (морковь, кд 5 мин, дом 30 блоков), охрана дерётся с монстрами и волками
 * (элективной в 2 раза сильнее), житель держится дома (15 блоков, ночью всегда у дома),
 * царь не двигается, прыгает в 2 раза выше, вечереет императора, жители растянут поколение
 * с 60 (+2 к каждой группе ежечасно). И по мелочи — фантомы боятся игроков с Котом.
 * <p>
 * #10: «рабочий» рубит ближайшее дерево в радиусе дома и подсаживает саженец той же
 * породы, «шахтёр» копает камень/руду под землёй рядом с домом — оба по кд как у фермера
 * (см. {@link #worker}/{@link #miner}).
 * <p>
 * Команды админа (Shift+ЛКМ/удар по зайцекролу → {@link me.darkz70.quirks.command.ZayceCommandMenu}):
 * можно назначить конкретного игрока (или нескольких) целью атаки — отдельно для
 * революционеров и отдельно для царских войск (охрана+элита), см.
 * {@link #revolutionerTargets()}/{@link #loyalistTargets()}.
 */
public final class ZayceKrolTask extends BukkitRunnable {

    private final VoidQuirksPlugin plugin;
    private final Map<UUID, Long> workCd = new HashMap<>();   // фермер/рабочий/шахтёр -> время след. работы
    private final Map<UUID, UUID> eliteAggro = new HashMap<>(); // элитный -> игрок помощи царя
    private final Map<UUID, UUID> guardAggro = new HashMap<>(); // охранник -> игрок
    private final Map<UUID, Long> tsarGreeting = new HashMap<>(); // царь -> когда молчал о императоре
    private final Map<UUID, Long> tsarSummonCd = new HashMap<>(); // царь -> когда закончится КД призыва
    // Команды админа (/zayce-команды, Shift+ПКМ по зайцекролу): цели атаки по фракциям —
    // применяются сразу ко ВСЕЙ фракции (а не к одному мобу) и сохраняются до сброса,
    // включая вновь заспавненных бойцов. Приоритет ниже персональной мести (eliteAggro/guardAggro).
    private final Set<UUID> revolutionerTargets = new HashSet<>(); // революционеры атакуют этих игроков
    private final Set<UUID> loyalistTargets = new HashSet<>();     // охрана+элита атакуют этих игроков
    // «Ярость»: удар по ЛЮБОМУ зайцекролу — он и все соседи в радиусе 40 блоков на 40 сек
    // превращаются в «убийцу» (красные глаза) и гонятся за обидчиком, см. onZayceHit().
    private static final double ANGRY_RADIUS = 40;
    private static final long ANGRY_DURATION_MS = 40_000L;
    private final Map<UUID, UUID> angryTarget = new HashMap<>(); // разъярённый зайцекрол -> обидчик
    private final Map<UUID, Long> angryUntil = new HashMap<>();  // разъярённый зайцекрол -> когда отпустит
    private final Map<UUID, Rabbit> angryRabbits = new HashMap<>(); // разъярённый зайцекрол: прямая ссылка (быстрый тик без сканов мира)
    private final Map<UUID, Long> angryAttackCooldown = new HashMap<>(); // разъярённый зайцекрол -> когда можно ударить снова
    /** Разъярённые зайцекролы бьют заметно чаще обычного удара раз в 10 сек. */
    private static final long ANGRY_ATTACK_COOLDOWN_MS = 700;
    private long lastHourTick = System.currentTimeMillis();

    public ZayceKrolTask(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        // отдельный быстрый тик (каждые 4 тика = 0.2 сек) только для погони/атаки разъярённых
        // зайцекролов — основной цикл run() крутится раз в 10 сек, и этого слишком редко для
        // плавной погони (выглядело как телепортация рывками).
        Bukkit.getScheduler().runTaskTimer(plugin, this::angryTick, 4L, 4L);
    }

    /** Живой изменяемый набор целей революционеров (для меню команд). */
    public Set<UUID> revolutionerTargets() {
        return revolutionerTargets;
    }

    /** Живой изменяемый набор целей царских войск — охрана+элита (для меню команд). */
    public Set<UUID> loyalistTargets() {
        return loyalistTargets;
    }

    /** Админ-спавн: один зайцекрол роли в точке. */
    public Rabbit spawnOne(Location at, Role role) {
        Rabbit rabbit = at.getWorld().spawn(at, Rabbit.class);
        ZayceKrol.convert(rabbit, role);
        return rabbit;
    }

    /** Админ-спавн: несколько зайцекролов заданной роли рядом с точкой (/quirk zayce ydochka). */
    public void spawnMany(Location at, Role role, int amount) {
        spawnPack(at.getWorld(), at, role, amount);
    }

    /**
     * Призыв удочкой зайцекролов (/quirk zayce ydochka): разбрасывает "amount" зайцекролов
     * заданной роли в области 3x3 блока вокруг точки (не всех в одну клетку), чтобы они
     * не давили друг друга и не застревали на одном блоке.
     */
    public void spawnManyInArea(Location at, Role role, int amount) {
        World world = at.getWorld();
        for (int i = 0; i < amount; i++) {
            Location spawnAt = at.clone().add((Math.random() - 0.5) * 3.0, 0.5, (Math.random() - 0.5) * 3.0);
            Rabbit rabbit = world.spawn(spawnAt, Rabbit.class);
            ZayceKrol.convert(rabbit, role);
        }
    }

    /** Админ-спавн полной колонии: царь + жители + охрана + фермер + элитный. */
    public void spawnColony(Location at) {
        spawnOne(at, Role.TSAR);
        spawnPack(at.getWorld(), at, Role.RESIDENT, 3);
        spawnPack(at.getWorld(), at, Role.GUARD, 2);
        spawnPack(at.getWorld(), at, Role.FARMER, 1);
        spawnPack(at.getWorld(), at, Role.ELITE, 1);
    }

    /** Админ-очистка: удалить ВСЕХ зайцекролов во всех мирах. Возвращает количество. */
    public int purgeAll() {
        int killed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Rabbit rabbit : world.getEntitiesByClass(Rabbit.class)) {
                if (ZayceKrol.isZayce(rabbit)) {
                    rabbit.remove();
                    killed++;
                }
            }
        }
        return killed;
    }

    /** Царь ударен: призвать 2 элитных и напасть на обидчика (императору — не дерёмся). */
    public void onTsarHit(Rabbit tsar, Player attacker) {
        if (plugin.quirks().levelOf(attacker, Quirk.BEDROCK) > 0) return; // «не действует на Бедрока»
        long now = System.currentTimeMillis();
        Long next = tsarSummonCd.get(tsar.getUniqueId());
        if (next != null && now < next) return;        // призыв — раз в 1 минуту
        tsarSummonCd.put(tsar.getUniqueId(), now + 60_000L);
        for (int i = 0; i < 2; i++) {
            Rabbit elite = tsar.getWorld().spawn(tsar.getLocation(), Rabbit.class);
            ZayceKrol.convert(elite, Role.ELITE);
            eliteAggro.put(elite.getUniqueId(), attacker.getUniqueId());
        }
        // и царь хилится 2 минуты подряд
        tsar.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.REGENERATION, 2400, 0, true, false));
    }

    public boolean hasAggro(Rabbit rabbit) {
        return eliteAggro.containsKey(rabbit.getUniqueId()) || guardAggro.containsKey(rabbit.getUniqueId());
    }

    /**
     * Удар по ЛЮБОМУ зайцекролу: он сам и все зайцекролы в радиусе {@link #ANGRY_RADIUS}
     * блоков на {@link #ANGRY_DURATION_MS} превращаются в «убийцу» (красные глаза,
     * {@code THE_KILLER_BUNNY}, имя остаётся прежним) и гонятся за обидчиком — пока
     * не истечёт время, они дерутся вместо обычных дел (см. {@link #handleAngry}).
     */
    public void onZayceHit(Rabbit victim, Player attacker) {
        if (plugin.quirks().levelOf(attacker, Quirk.BEDROCK) > 0) return; // «не действует на Бедрока»
        long until = System.currentTimeMillis() + ANGRY_DURATION_MS;
        makeAngry(victim, attacker.getUniqueId(), until);
        for (Entity entity : victim.getNearbyEntities(ANGRY_RADIUS, ANGRY_RADIUS, ANGRY_RADIUS)) {
            if (entity instanceof Rabbit other && ZayceKrol.isZayce(other)) {
                makeAngry(other, attacker.getUniqueId(), until);
            }
        }
    }

    private void makeAngry(Rabbit rabbit, UUID attackerId, long until) {
        var pdc = rabbit.getPersistentDataContainer();
        if (!pdc.has(Keys.zkOrigType, PersistentDataType.STRING)) {
            pdc.set(Keys.zkOrigType, PersistentDataType.STRING, rabbit.getRabbitType().name());
        }
        rabbit.setRabbitType(Rabbit.Type.THE_KILLER_BUNNY);
        if (!rabbit.hasAI()) rabbit.setAI(true); // например «Учёный» — ему обычно ИИ выключен
        UUID id = rabbit.getUniqueId();
        angryTarget.put(id, attackerId);
        angryUntil.put(id, until);
        angryRabbits.put(id, rabbit);
        // двигаются быстрее, пока злые — иначе погоня на фоне редкого тика выглядит вялой
        int ticks = (int) Math.max(20, (until - System.currentTimeMillis()) / 50 + 20);
        rabbit.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 1, false, false));
    }

    /** true — зайцекрол сейчас в «ярости»; саму погоню/атаку делает {@link #angryTick()} чаще. */
    private boolean handleAngry(Rabbit rabbit, Role role) {
        UUID id = rabbit.getUniqueId();
        Long until = angryUntil.get(id);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            revertAngry(rabbit, role);
            return false;
        }
        angryRabbits.putIfAbsent(id, rabbit); // на случай рестарта/рассинхрона карт
        return true;
    }

    /**
     * Быстрый тик (каждые 0.2 сек, см. конструктор) — погоня и атака разъярённых
     * зайцекролов. Вынесено из основного 10-секундного {@link #run()}, иначе погоня
     * обновлялась раз в 10 сек и выглядела как рывки телепортом; удар тоже раньше
     * мог случиться лишь раз в 10 сек. Сейчас бьют с {@link #ANGRY_ATTACK_COOLDOWN_MS}.
     */
    private void angryTick() {
        if (angryRabbits.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (UUID id : new java.util.ArrayList<>(angryRabbits.keySet())) {
            Rabbit rabbit = angryRabbits.get(id);
            Long until = angryUntil.get(id);
            if (rabbit == null || !rabbit.isValid() || until == null) {
                angryRabbits.remove(id);
                angryAttackCooldown.remove(id);
                continue;
            }
            if (now >= until) continue; // истечение/откат формы — забота run()/handleAngry()
            if (rabbit.isLeashed()) continue; // админ ведёт на поводке — в бой не лезем
            UUID attackerId = angryTarget.get(id);
            Player attacker = attackerId != null ? Bukkit.getPlayer(attackerId) : null;
            if (attacker == null || !attacker.isOnline() || attacker.getWorld() != rabbit.getWorld()
                    || plugin.quirks().levelOf(attacker, Quirk.BEDROCK) > 0) {
                continue;
            }
            double distSq = rabbit.getLocation().distanceSquared(attacker.getLocation());
            if (distSq < 2.5) {
                Long cd = angryAttackCooldown.get(id);
                if (cd == null || now >= cd) {
                    attacker.damage(4.0, rabbit);
                    angryAttackCooldown.put(id, now + ANGRY_ATTACK_COOLDOWN_MS);
                }
            } else if (distSq > 30 * 30) {
                rabbit.teleport(attacker.getLocation());
            } else {
                // вызываем каждый быстрый тик (0.2 сек) — цель живая, путь должен постоянно
                // обновляться вслед за игроком, а не «протухать» как раньше раз в 10 сек
                org.bukkit.entity.Mob mob = rabbit;
                mob.getPathfinder().moveTo(attacker.getLocation(), 1.4);
            }
        }
    }

    /** Истекла «ярость»: возвращаем исходный окрас и (для Учёного) снова глушим ИИ. */
    private void revertAngry(Rabbit rabbit, Role role) {
        UUID id = rabbit.getUniqueId();
        angryTarget.remove(id);
        angryUntil.remove(id);
        angryRabbits.remove(id);
        angryAttackCooldown.remove(id);
        var pdc = rabbit.getPersistentDataContainer();
        String orig = pdc.get(Keys.zkOrigType, PersistentDataType.STRING);
        if (orig != null) {
            try {
                rabbit.setRabbitType(Rabbit.Type.valueOf(orig));
            } catch (IllegalArgumentException ignored) { }
            pdc.remove(Keys.zkOrigType);
        }
        if (role == Role.SCIENTIST) rabbit.setAI(false);
    }

    @Override
    public void run() {
        for (World world : Bukkit.getWorlds()) {
            for (Rabbit rabbit : world.getEntitiesByClass(Rabbit.class)) {
                if (!ZayceKrol.isZayce(rabbit) || !rabbit.isValid()) continue;
                try {
                    behave(rabbit, ZayceKrol.roleOf(rabbit));
                } catch (Exception ignored) { }
            }
        }
        if (System.currentTimeMillis() - lastHourTick >= 3_600_000L) {
            lastHourTick = System.currentTimeMillis();
            hourlyGrowth();
        }
    }

    // ---------- поведение ----------

    /** #9: минимальная самооборона — бьёт враждебных мобов в упор, даже не гоняясь
     *  за ними специально. Срабатывает для ЛЮБОГО зайцекрола любой роли (охрана/элита
     *  и так гонялись за монстрами через {@link #repelMonsters}, но только если до
     *  этого не сработали более приоритетные ветки поведения — остальные роли вообще
     *  никак не реагировали на хищников вплотную к себе). */
    private static final double SELF_DEFENSE_RADIUS = 2.0;

    private void selfDefense(Rabbit rabbit) {
        double r2 = SELF_DEFENSE_RADIUS * SELF_DEFENSE_RADIUS;
        for (Entity entity : rabbit.getNearbyEntities(SELF_DEFENSE_RADIUS, SELF_DEFENSE_RADIUS, SELF_DEFENSE_RADIUS)) {
            if (!(entity instanceof Monster monster)) continue;
            if (rabbit.getLocation().distanceSquared(monster.getLocation()) > r2) continue;
            monster.damage(2.0, rabbit);
        }
    }

    private void behave(Rabbit rabbit, Role role) {
        selfDefense(rabbit); // #9: минимум — урон хищникам в радиусе 2 блоков, для всех ролей
        if (handleAngry(rabbit, role)) return; // в «ярости» — гонится за обидчиком вместо обычных дел
        switch (role) {
            case FARMER -> farmer(rabbit);
            case GUARD -> guard(rabbit, 4.0);
            case ELITE -> {
                elite(rabbit);
                guard(rabbit, 8.0); // вдвое эффективнее
            }
            case RESIDENT -> resident(rabbit);
            case TSAR -> tsar(rabbit);
            case SERVANT -> servant(rabbit);
            case DEPUTY -> deputy(rabbit);
            case REVOLUTIONER -> revolutioner(rabbit);
            case WORKER -> worker(rabbit);
            case MINER -> miner(rabbit);
            case SCIENTIST -> scientist(rabbit);
        }
    }

    /**
     * Учёный: сидит на месте спавна НАВСЕГДА — вообще не ходит (ни патрулирования, ни погони).
     * ИИ уже выключен целиком в {@link ZayceKrol#convert}, здесь только подстраховка —
     * если его всё же сдвинуло (толчок, вода, поршень), возвращаем на точку дома.
     */
    private void scientist(Rabbit rabbit) {
        // админ ведёт его на поводке (см. ZayceKrolListener#onLeash) — не мешаем,
        // ИИ временно включён специально, чтобы поводок мог тащить моба за собой
        if (rabbit.isLeashed()) return;
        if (rabbit.hasAI()) rabbit.setAI(false); // подстраховка на случай внешнего сброса ИИ
        Location home = ZayceKrol.homeOf(rabbit);
        if (rabbit.getLocation().distanceSquared(home) > 0.25) {
            rabbit.teleport(home);
        }
    }

    private void farmer(Rabbit rabbit) {
        Location home = ZayceKrol.homeOf(rabbit);
        double homeRadius = plugin.getConfig().getDouble("zaycekrol.farmer-home-radius", 30);
        if (rabbit.getLocation().distanceSquared(home) > homeRadius * homeRadius) {
            walkTo(rabbit, home); // дом единственное, куда он вообще может уйти без грядки
            return;
        }
        long cdMs = plugin.getConfig().getLong("zaycekrol.farmer-cooldown-minutes", 5) * 60_000L;
        Long next = workCd.get(rabbit.getUniqueId());
        long nowMs = System.currentTimeMillis();
        if (next != null) {
            if (nowMs < next) return;
        } else if (Math.random() > 0.05) {
            return; // не толпимся бегать по полю
        }
        Block soil = findField(rabbit, home, homeRadius);
        if (soil == null) return;
        walkTo(rabbit, soil.getLocation().add(0.5, 1, 0.5));
        if (rabbit.getLocation().distanceSquared(soil.getLocation().add(0.5, 1, 0.5)) < 4) {
            workField(soil);
            workCd.put(rabbit.getUniqueId(), nowMs + cdMs);
        }
    }

    @Nullable
    private Block findField(Rabbit rabbit, Location home, double radius) {
        int r = (int) radius;
        Block found = null;
        double best = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx += 2) {
            for (int dz = -r; dz <= r; dz += 2) {
                Location at = home.clone().add(dx, 0, dz);
                if (at.distanceSquared(home) > radius * radius) continue;
                Block block = at.getWorld().getHighestBlockAt(at).getRelative(0, -1, 0);
                if (block.getType() != Material.FARMLAND) continue;
                Block crop = block.getRelative(0, 1, 0);
                // только посевы моркови или пустые грядки
                if (crop.getType() == Material.CARROTS || crop.getType().isAir()) {
                    double dist = rabbit.getLocation().distanceSquared(block.getLocation());
                    if (dist < best) {
                        best = dist;
                        found = block;
                    }
                }
            }
        }
        return found;
    }

    private void workField(Block soil) {
        Block crop = soil.getRelative(0, 1, 0);
        if (crop.getType() == Material.CARROTS && crop.getBlockData() instanceof Ageable age) {
            if (age.getAge() >= age.getMaximumAge()) {
                crop.breakNaturally();         // выкопал
                crop.setType(Material.CARROTS); // посадил
            }
        } else if (crop.getType().isAir()) {
            crop.setType(Material.CARROTS);    // посадил на пустую грядку
        }
    }

    /**
     * #10: «рабочий» — лесоруб. Как фермер, только вместо грядок рубит ближайшее
     * бревно в радиусе от дома (кд как у фермера) и, если знает подходящий саженец
     * для этой породы дерева, сразу сажает его на освободившееся место.
     */
    private void worker(Rabbit rabbit) {
        Location home = ZayceKrol.homeOf(rabbit);
        double homeRadius = plugin.getConfig().getDouble("zaycekrol.worker-home-radius", 30);
        if (rabbit.getLocation().distanceSquared(home) > homeRadius * homeRadius) {
            walkTo(rabbit, home);
            return;
        }
        long cdMs = plugin.getConfig().getLong("zaycekrol.worker-cooldown-minutes", 5) * 60_000L;
        Long next = workCd.get(rabbit.getUniqueId());
        long nowMs = System.currentTimeMillis();
        if (next != null) {
            if (nowMs < next) return;
        } else if (Math.random() > 0.05) {
            return; // не толпимся бегать по лесу
        }
        Block log = findLog(rabbit, home, homeRadius);
        if (log == null) return;
        walkTo(rabbit, log.getLocation().add(0.5, 0.5, 0.5));
        if (rabbit.getLocation().distanceSquared(log.getLocation().add(0.5, 0.5, 0.5)) < 4) {
            Material sapling = saplingFor(log.getType());
            log.breakNaturally();
            if (sapling != null) log.setType(sapling);
            workCd.put(rabbit.getUniqueId(), nowMs + cdMs);
        }
    }

    @Nullable
    private Block findLog(Rabbit rabbit, Location home, double radius) {
        int r = (int) radius;
        Block found = null;
        double best = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx += 2) {
            for (int dz = -r; dz <= r; dz += 2) {
                Location at = home.clone().add(dx, 0, dz);
                if (at.distanceSquared(home) > radius * radius) continue;
                Block ground = at.getWorld().getHighestBlockAt(at);
                // ствол дерева стоит прямо на/у самого верхнего блока колонки
                for (int dy = -1; dy <= 1; dy++) {
                    Block candidate = ground.getRelative(0, dy, 0);
                    if (!candidate.getType().name().endsWith("_LOG")) continue;
                    double dist = rabbit.getLocation().distanceSquared(candidate.getLocation());
                    if (dist < best) {
                        best = dist;
                        found = candidate;
                    }
                }
            }
        }
        return found;
    }

    @Nullable
    private static Material saplingFor(Material log) {
        return switch (log) {
            case OAK_LOG -> Material.OAK_SAPLING;
            case SPRUCE_LOG -> Material.SPRUCE_SAPLING;
            case BIRCH_LOG -> Material.BIRCH_SAPLING;
            case JUNGLE_LOG -> Material.JUNGLE_SAPLING;
            case ACACIA_LOG -> Material.ACACIA_SAPLING;
            case DARK_OAK_LOG -> Material.DARK_OAK_SAPLING;
            case CHERRY_LOG -> Material.CHERRY_SAPLING;
            default -> null; // мангровые/грибные и т.п. — просто не пересаживаем
        };
    }

    /**
     * #10: «шахтёр» — копает камень/руду в радиусе от дома, не выше уровня дома
     * (под землёй/в пещерах рядом), кд как у фермера. Ничего не досаживает —
     * ресурсы просто выпадают предметами на земле рядом с местом добычи.
     */
    private void miner(Rabbit rabbit) {
        Location home = ZayceKrol.homeOf(rabbit);
        double homeRadius = plugin.getConfig().getDouble("zaycekrol.miner-home-radius", 20);
        if (rabbit.getLocation().distanceSquared(home) > homeRadius * homeRadius) {
            walkTo(rabbit, home);
            return;
        }
        long cdMs = plugin.getConfig().getLong("zaycekrol.miner-cooldown-minutes", 5) * 60_000L;
        Long next = workCd.get(rabbit.getUniqueId());
        long nowMs = System.currentTimeMillis();
        if (next != null) {
            if (nowMs < next) return;
        } else if (Math.random() > 0.05) {
            return; // не толпимся долбить одну и ту же жилу
        }
        Block ore = findOre(rabbit, home, homeRadius);
        if (ore == null) return;
        walkTo(rabbit, ore.getLocation().add(0.5, 0.5, 0.5));
        if (rabbit.getLocation().distanceSquared(ore.getLocation().add(0.5, 0.5, 0.5)) < 4) {
            ore.breakNaturally();
            workCd.put(rabbit.getUniqueId(), nowMs + cdMs);
        }
    }

    private static boolean isMinable(Material type) {
        String name = type.name();
        return name.endsWith("_ORE") || type == Material.STONE || type == Material.COBBLESTONE
                || type == Material.DEEPSLATE || type == Material.COBBLED_DEEPSLATE
                || type == Material.ANDESITE || type == Material.DIORITE || type == Material.GRANITE
                || type == Material.TUFF || type == Material.CALCITE;
    }

    @Nullable
    private Block findOre(Rabbit rabbit, Location home, double radius) {
        int r = (int) radius;
        double depth = plugin.getConfig().getDouble("zaycekrol.miner-depth", 12);
        Block found = null;
        double best = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx += 2) {
            for (int dz = -r; dz <= r; dz += 2) {
                for (int dy = -((int) depth); dy <= 2; dy += 2) {
                    Location at = home.clone().add(dx, dy, dz);
                    if (at.distanceSquared(home) > radius * radius) continue;
                    Block block = at.getWorld().getBlockAt(at);
                    if (!isMinable(block.getType())) continue;
                    double dist = rabbit.getLocation().distanceSquared(block.getLocation());
                    if (dist < best) {
                        best = dist;
                        found = block;
                    }
                }
            }
        }
        return found;
    }

    private void guard(Rabbit rabbit, double damage) {
        Role role = ZayceKrol.roleOf(rabbit);
        UUID aggroId = role == Role.ELITE ? eliteAggro.get(rabbit.getUniqueId())
                : guardAggro.get(rabbit.getUniqueId());
        if (aggroId != null) {
            Player victim = Bukkit.getPlayer(aggroId);
            if (victim == null || !victim.isOnline()
                    || victim.getWorld() != rabbit.getWorld()) {
                eliteAggro.remove(rabbit.getUniqueId());
                guardAggro.remove(rabbit.getUniqueId());
            } else if (walkTo(rabbit, victim.getLocation())) {
                victim.damage(damage, rabbit);
                if (victim.getHealth() <= 0 || plugin.quirks().levelOf(victim, Quirk.BEDROCK) > 0) {
                    eliteAggro.remove(rabbit.getUniqueId());
                    guardAggro.remove(rabbit.getUniqueId());
                }
            }
            return;
        }
        // команда админа (ниже приоритетом, чем личная месть за удар царя выше)
        if (!loyalistTargets.isEmpty()) {
            Player ordered = nearestOnlineTarget(rabbit, loyalistTargets);
            if (ordered != null) {
                if (walkTo(rabbit, ordered.getLocation())) {
                    ordered.damage(damage, rabbit);
                }
                return;
            }
        }
        // держится рядом со своими зайцекролами
        Rabbit friend = nearestZayce(rabbit, plugin.getConfig().getDouble("zaycekrol.guard-radius", 14));
        if (friend != null && friend.getLocation().distanceSquared(rabbit.getLocation())
                > plugin.getConfig().getDouble("zaycekrol.guard-scan", 6) * plugin.getConfig().getDouble("zaycekrol.guard-scan", 6)) {
            walkTo(rabbit, friend.getLocation());
        }
        // революционер для стражи — всегда нарошник
        for (Entity entity : rabbit.getNearbyEntities(12, 5, 12)) {
            if (entity instanceof Rabbit other && ZayceKrol.isZayce(other)
                    && ZayceKrol.roleOf(other) == Role.REVOLUTIONER) {
                walkTo(rabbit, other.getLocation());
                if (rabbit.getLocation().distanceSquared(other.getLocation()) < 2.5) {
                    other.damage(damage, rabbit);
                }
                return;
            }
        }
        // злодеи, которые напали на стража или на игрока — разбираемся
        for (Entity entity : rabbit.getNearbyEntities(14, 6, 14)) {
            if (entity instanceof org.bukkit.entity.Monster monster) {
                var mtarget = monster.getTarget();
                boolean hitsGuard = mtarget != null && mtarget.getUniqueId().equals(rabbit.getUniqueId());
                boolean hitsPlayer = mtarget instanceof Player mplayer
                        && mplayer.getWorld().equals(rabbit.getWorld());
                if (hitsGuard || hitsPlayer) {
                    walkTo(rabbit, monster.getLocation());
                    if (rabbit.getLocation().distanceSquared(monster.getLocation()) < 2.5) {
                        monster.damage(damage, rabbit);
                    }
                    return;
                }
            }
        }

        // волки, лисы и коты — врождённая вражда (ручных питомцев игроков не трогаем,
        // как и ручных волков ниже — иначе охрана задирала бы даже Кота с причудой «Кот»)
        for (Entity entity : rabbit.getNearbyEntities(10, 5, 10)) {
            if (entity instanceof org.bukkit.entity.Cat cat && !cat.isTamed()) {
                walkTo(rabbit, cat.getLocation());
                if (rabbit.getLocation().distanceSquared(cat.getLocation()) < 2.5) {
                    cat.damage(damage, rabbit);
                }
                return;
            }
            if (entity instanceof org.bukkit.entity.Fox fox) {
                walkTo(rabbit, fox.getLocation());
                if (rabbit.getLocation().distanceSquared(fox.getLocation()) < 2.5) {
                    fox.damage(damage, rabbit);
                }
                return;
            }
            if (entity instanceof Wolf wolf && !wolf.isTamed()) {
                walkTo(rabbit, wolf.getLocation());
                if (rabbit.getLocation().distanceSquared(wolf.getLocation()) < 2.5) {
                    wolf.damage(damage, rabbit);
                }
                return;
            }
        }
        repelMonsters(rabbit, damage);
    }

    private void elite(Rabbit rabbit) {
        // элитка держится при царе
        Rabbit tsar = nearestRole(rabbit, Role.TSAR, 24);
        if (tsar != null && tsar.getLocation().distanceSquared(rabbit.getLocation()) > 64) {
            walkTo(rabbit, tsar.getLocation());
        }
    }

    private void repelMonsters(Rabbit rabbit, double damage) {
        for (Entity entity : rabbit.getNearbyEntities(8, 4, 8)) {
            if (!(entity instanceof Monster monster)) continue;
            // убивает агрессивных мобов (элитка — вдвое больней)
            if (rabbit.getLocation().distanceSquared(monster.getLocation()) < 2.5) {
                monster.damage(damage, rabbit);
            }
            // а те, что подальше, — бегут сломя голову
            Vector away = monster.getLocation().toVector().subtract(rabbit.getLocation().toVector());
            away.setY(0);
            if (away.lengthSquared() > 0.01) {
                monster.setVelocity(monster.getVelocity().add(away.normalize().multiply(0.6)));
            }
            monster.setTarget(null);
        }
    }

    private void resident(Rabbit rabbit) {
        Location home = ZayceKrol.homeOf(rabbit);
        double radius = plugin.getConfig().getDouble("zaycekrol.resident-home-radius", 15);
        boolean night = rabbit.getWorld().getTime() >= 13000L && rabbit.getWorld().getTime() <= 23000L;
        if (night) {
            walkTo(rabbit, home); // ночью — строго домой
        } else if (rabbit.getLocation().distanceSquared(home) > radius * radius) {
            walkTo(rabbit, home); // дальше 15 блоков — только домой
        }
        // поколение в имени
        rabbit.customName(me.darkz70.quirks.util.Msg.color(
                "&eЗайцекрол &7· &fЖитель &7(пок. &f" + ZayceKrol.genOf(rabbit) + "&7)"));
    }

    private void tsar(Rabbit rabbit) {
        // админ ведёт царя на поводке (см. ZayceKrolListener#onLeash/onUnleash) — пока
        // ведёт, не дёргаем его обратно; новое место станет домом после отвязывания
        if (!rabbit.isLeashed()) {
            Location home = ZayceKrol.homeOf(rabbit);
            if (rabbit.getLocation().distanceSquared(home) > 1) {
                rabbit.teleport(home); // стоит на месте, где его последний раз оставил админ
            }
        }
        rabbit.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 220, 1, true, false, false)); // ×2 прыг
        // приветствие императора
        Long next = tsarGreeting.get(rabbit.getUniqueId());
        long nowMs = System.currentTimeMillis();
        if (next != null && nowMs < next) return;
        double radius = plugin.getConfig().getDouble("zaycekrol.tsar-call-radius", 30);
        Player emperor = null;
        for (Entity entity : rabbit.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Player player
                    && plugin.quirks().levelOf(player, Quirk.BEDROCK) > 0) {
                emperor = player;
                break;
            }
        }
        if (emperor == null) return;
        for (Player listener : rabbit.getWorld().getPlayers()) {
            if (listener.getLocation().distanceSquared(rabbit.getLocation()) <= radius * radius) {
                listener.sendMessage(me.darkz70.quirks.util.Msg.color(
                        "&6👑 Царь: &fЗдравствуйте, император"));
            }
        }
        rabbit.getWorld().playSound(rabbit.getLocation(),
                org.bukkit.Sound.ENTITY_RABBIT_AMBIENT, 1.5f, 0.6f);
        tsarGreeting.put(rabbit.getUniqueId(), nowMs + 600_000L); // раз в 10 минут максимум
    }

    // ---------- рост колоний (каждый час) ----------

    /** Слуга: ходит рядом с царём (до 4 блоков). */
    private void servant(Rabbit rabbit) {
        Rabbit tsar = nearestRole(rabbit, Role.TSAR, 24);
        if (tsar != null && tsar.getLocation().distanceSquared(rabbit.getLocation()) > 16) {
            walkTo(rabbit, tsar.getLocation());
        }
    }

    /** Депутат: держится в округе царя (до 20 блоков), носит имя своей партии. */
    private void deputy(Rabbit rabbit) {
        Rabbit tsar = nearestRole(rabbit, Role.TSAR, 40);
        if (tsar != null && tsar.getLocation().distanceSquared(rabbit.getLocation()) > 20 * 20) {
            walkTo(rabbit, tsar.getLocation());
        }
        // депутаты носят имя своей партии (индивидуальная PDC-партия приоритетнее конфига)
        org.bukkit.NamespacedKey partyKey = new org.bukkit.NamespacedKey(plugin, "zayce.party");
        org.bukkit.NamespacedKey nameKey = new org.bukkit.NamespacedKey(plugin, "zayce.name");
        String party = rabbit.getPersistentDataContainer()
                .get(partyKey, org.bukkit.persistence.PersistentDataType.STRING);
        if (party == null) {
            party = plugin.getConfig().getString("zaycekrol.deputy-party", "Без партии");
        }
        String mobName = rabbit.getPersistentDataContainer()
                .get(nameKey, org.bukkit.persistence.PersistentDataType.STRING);
        rabbit.customName(me.darkz70.quirks.util.Msg.color(
                (mobName == null ? "&eЗайцекрол" : "&e" + mobName) + " &7\u00B7 &fДепутат &8(&d" + party + "&8)"));
    }

    /** Недовольные (революционеры): охотятся на царя, охрану и элиту — либо на цель админа. */
    private void revolutioner(Rabbit rabbit) {
        if (!revolutionerTargets.isEmpty()) {
            Player ordered = nearestOnlineTarget(rabbit, revolutionerTargets);
            if (ordered != null) {
                walkTo(rabbit, ordered.getLocation());
                if (rabbit.getLocation().distanceSquared(ordered.getLocation()) < 2.5) {
                    ordered.damage(4.0, rabbit);
                }
                return;
            }
        }
        Rabbit target = nearestRole(rabbit, Role.TSAR, 30);
        if (target == null) {
            Rabbit g = nearestRole(rabbit, Role.GUARD, 30);
            Rabbit e = nearestRole(rabbit, Role.ELITE, 30);
            if (g != null && e != null) {
                target = g.getLocation().distanceSquared(rabbit.getLocation())
                        <= e.getLocation().distanceSquared(rabbit.getLocation()) ? g : e;
            } else {
                target = g != null ? g : e;
            }
        }
        if (target == null) return;
        walkTo(rabbit, target.getLocation());
        if (rabbit.getLocation().distanceSquared(target.getLocation()) < 2.5) {
            target.damage(4.0, rabbit);
        }
    }


    private void hourlyGrowth() {
        // базовое поколение для НОВЫХ жителей растёт вместе со всеми остальными —
        // иначе новобранцы навсегда стартовали бы со старого фиксированного числа
        // (раньше — жёстко 60), даже когда у колонии давно пошли сотни поколений.
        int newBaseGen = ZayceKrol.baseGen() + 1;
        ZayceKrol.setBaseGen(newBaseGen);
        plugin.getConfig().set("zaycekrol.base-gen", newBaseGen);
        plugin.saveConfig();
        for (World world : Bukkit.getWorlds()) {
            var residents = world.getEntitiesByClass(Rabbit.class).stream()
                    .filter(r -> ZayceKrol.isZayce(r) && ZayceKrol.roleOf(r) == Role.RESIDENT && r.isValid())
                    .toList();
            if (residents.isEmpty()) continue;
            // поколение +1 всем жителям
            for (Rabbit resident : residents) {
                ZayceKrol.genInc(resident);
            }
            // +2 к каждой группе от лица каждого «центра» жителей (не больше капа)
            int capR = plugin.getConfig().getInt("zaycekrol.cap-residents", 30);
            int capG = plugin.getConfig().getInt("zaycekrol.cap-guards", 10);
            int capE = plugin.getConfig().getInt("zaycekrol.cap-elite", 6);
            Location core = null;
            Rabbit tsar = nearestRole(residents.get(0), Role.TSAR, 80);
            core = tsar != null ? tsar.getLocation() : ZayceKrol.homeOf(residents.get(0));
            seal: {
                long countR = countRole(world, Role.RESIDENT);
                if (countR < capR) spawnPack(world, core, Role.RESIDENT, 2);
                long countG = countRole(world, Role.GUARD);
                if (countG < capG) spawnPack(world, core, Role.GUARD, 2);
                long countE = countRole(world, Role.ELITE);
                if (countE < capE) spawnPack(world, core, Role.ELITE, 2);
                break seal;
            }
        }
    }

    private long countRole(World world, Role role) {
        return world.getEntitiesByClass(Rabbit.class).stream()
                .filter(r -> ZayceKrol.isZayce(r) && ZayceKrol.roleOf(r) == role).count();
    }

    private void spawnPack(World world, Location where, Role role, int amount) {
        for (int i = 0; i < amount; i++) {
            Rabbit rabbit = world.spawn(where.clone().add((Math.random() - 0.5) * 4, 1.5, (Math.random() - 0.5) * 4), Rabbit.class);
            ZayceKrol.convert(rabbit, role);
        }
    }

    // ---------- утилити ----------

    @Nullable
    private Rabbit nearestRole(Rabbit from, Role role, double radius) {
        Rabbit best = null;
        double bestDist = radius * radius;
        for (Entity entity : from.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Rabbit other && other != from
                    && ZayceKrol.isZayce(other) && ZayceKrol.roleOf(other) == role) {
                double dist = other.getLocation().distanceSquared(from.getLocation());
                if (dist < bestDist) {
                    bestDist = dist;
                    best = other;
                }
            }
        }
        return best;
    }

    /**
     * Ближайший онлайн-игрок из набора целей, назначенных админом (меню команд,
     * см. {@link #revolutionerTargets()}/{@link #loyalistTargets()}) — тот же мир,
     * не «Бедрок» (на императора зайцекролы не нападают, см. {@link #onTsarHit}).
     */
    @Nullable
    private Player nearestOnlineTarget(Rabbit rabbit, Set<UUID> targets) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        for (UUID id : targets) {
            Player candidate = Bukkit.getPlayer(id);
            if (candidate == null || !candidate.isOnline() || candidate.getWorld() != rabbit.getWorld()) continue;
            if (plugin.quirks().levelOf(candidate, Quirk.BEDROCK) > 0) continue;
            double dist = candidate.getLocation().distanceSquared(rabbit.getLocation());
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    @Nullable
    private Rabbit nearestZayce(Rabbit from, double radius) {
        Rabbit best = null;
        double bestDist = radius * radius;
        for (Entity entity : from.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof Rabbit other && other != from && ZayceKrol.isZayce(other)) {
                double dist = other.getLocation().distanceSquared(from.getLocation());
                if (dist < bestDist) {
                    bestDist = dist;
                    best = other;
                }
            }
        }
        return best;
    }

    private final Set<UUID> walking = new HashSet<>();

    /** Идёт к цели (или телепортится, если далеко). true — уже рядом. */
    private boolean walkTo(Rabbit rabbit, Location to) {
        if (rabbit.getLocation().distanceSquared(to) < 2.5) return true;
        if (rabbit.getLocation().distanceSquared(to) > 30 * 30) {
            rabbit.teleport(to);
            return true;
        }
        paperPath(rabbit, to);
        return false;
    }

    private void paperPath(Rabbit rabbit, Location to) {
        if (!walking.add(rabbit.getUniqueId())) return;
        new BukkitRunnable() {
            @Override
            public void run() {
                walking.remove(rabbit.getUniqueId());
                if (!rabbit.isValid()) return;
                org.bukkit.entity.Mob mob = rabbit;
                mob.getPathfinder().moveTo(to);
            }
        }.runTaskLater(plugin, 40L);
    }
}
