package me.darkz70.quirks.mechanic;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Световые мечи (ивент до конца ноября).
 *
 * Через минуту после захода игроку открывается выбор стороны:
 * светлая (синий меч) / тёмная (красный меч). Меч живёт в инвентаре
 * до конца ноября (таймер в описании), неразрушим, нельзя зачаровать,
 * нельзя выбросить, при смерти не падает — возвращается сам.
 *
 * Характеристики: 7 урона, «облик огня IV» (зачарование, не снимается).
 * ПКМ светлым мечом — предложение перейти на тёмную сторону;
 * отказ — следующее предложение через 24 часа. Тёмная сторона
 * обратно на светлую перейти НЕ может.
 */
public final class SaberSystem implements Listener {

    private record ChoiceHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private record SwitchHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final VoidQuirksPlugin plugin;

    /** Атака световым мечом: раз в 5 секунд на игрока дополнительно плюёт харчком ламы. */
    private final java.util.Map<java.util.UUID, Long> spitCooldown = new java.util.HashMap<>();
    private static final long SPIT_COOLDOWN_MS = 5_000L;

    /**
     * Связь с деревом прокачки ({@link SaberProgression}) — она ставится ПОСЛЕ создания
     * обоих объектов через {@link #setProgressionHook}, чтобы не плодить цикл в конструкторах.
     * Если прокачка выключена/не инициализирована, все хуки просто возвращают значения
     * «по умолчанию» (как было раньше, без дерева прокачки).
     */
    public interface ProgressionHook {
        /** Донашить зачарования/эффекты меча по купленным уровням игрока. */
        void enhanceSaber(Player player, ItemStack saber);
        /** Каждый N-й выстрел луча бьёт молнией (по умолчанию 5). */
        int lightningEveryNShots(Player player);
        /** Бонус к урону луча сверху базового (по умолчанию 0). */
        double beamDamageBonus(Player player);
        /** Если у цели активен щит (Путь Стороны ур.3) — урон уходит обратно стрелку, true = обработано. */
        boolean reflectBeamIfShielded(Player shooter, org.bukkit.entity.LivingEntity target, double damage);
    }

    private ProgressionHook progressionHook;

    public void setProgressionHook(ProgressionHook hook) {
        this.progressionHook = hook;
    }

    public SaberSystem(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        // Баг: раньше мечи у уже залогиненных игроков НЕ пропадали сразу, когда
        // ивент заканчивался — очистка срабатывала только при заходе/респавне,
        // а у тех, кто сидел на сервере без перезахода, клинок так и оставался
        // навсегда. Теперь раз в минуту метём ВСЕХ онлайн-игроков — если ивент
        // истёк, у любого держателя клинок исчезает, не дожидаясь релога.
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!eventOver()) return;
            for (Player player : Bukkit.getOnlinePlayers()) {
                purgeIfExpired(player);
            }
        }, 1200L, 1200L); // раз в минуту
    }

    // ---------- конфиг/время ----------

    private boolean enabled() {
        return plugin.getConfig().getBoolean("saber.enabled", true);
    }

    /** Ивент горит до этой даты включительно-исключительно (по умолчанию 1 декабря). */
    private LocalDate untilDate() {
        try {
            return LocalDate.parse(plugin.getConfig().getString("saber.until-date", "2026-12-01"));
        } catch (Exception ex) {
            return LocalDate.of(2026, 12, 1);
        }
    }

    private boolean expired() {
        return !LocalDate.now().isBefore(untilDate());
    }

    /**
     * Ивент реально закончен — либо по дате, либо потому что админ выключил его
     * флагом {@code saber.enabled: false}. Раньше очистка клинков ({@link
     * #purgeIfExpired}) смотрела ТОЛЬКО на дату — из-за этого выключение ивента
     * флагом (не дожидаясь даты) корректно блокировало выдачу новых мечей/меню
     * выбора стороны, но НЕ забирало уже выданные клинки у тех, кто их держал —
     * отсюда баг «ивент закончился, а у челов мечи не пропали».
     */
    private boolean eventOver() {
        return !enabled() || expired();
    }

    private long declineCooldownMillis() {
        return plugin.getConfig().getLong("saber.decline-cooldown-hours", 24) * 3_600_000L;
    }

    // ---------- сторона игрока ----------

    public String side(Player player) {
        String s = player.getPersistentDataContainer().get(Keys.saberSide, PersistentDataType.STRING);
        return s == null ? "" : s;
    }

    private void setSide(Player player, String side) {
        player.getPersistentDataContainer().set(Keys.saberSide, PersistentDataType.STRING, side);
    }

    private long declinedUntil(Player player) {
        Long v = player.getPersistentDataContainer().get(Keys.saberDecline, PersistentDataType.LONG);
        return v == null ? 0 : v;
    }

    // ---------- предмет ----------

    public boolean isSaber(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return Boolean.TRUE.equals(item.getItemMeta().getPersistentDataContainer()
                .get(Keys.saberItem, PersistentDataType.BOOLEAN));
    }

    /** true — тёмная сторона (красный клинок/луч), false — светлая (синий клинок/луч). */
    public boolean isDarkSaber(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        var cmd = item.getItemMeta().getCustomModelDataComponent();
        return cmd.getStrings().contains("void_saber_dark");
    }

    /** Собирает меч выбранной стороны (таймер пересчитывается при каждой выдаче). */
    public ItemStack makeSaber(Player owner, boolean dark) {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD); // алмазный базис; 3D-модель/текстура — из ресурспака по custom_model_data
        sword.editMeta(meta -> {
            meta.displayName(Msg.color(dark
                    ? "&c&lТёмный световой меч"
                    : "&b&lСветовой меч"));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            lore.add(Msg.color(dark ? "&5Сторона: ТЁМНАЯ (красный клинок)" : "&3Сторона: СВЕТЛАЯ (синий клинок)"));
            lore.add(Msg.color("&6Осталось до конца ноября: &f" + countdownText()));
            if (!dark) {
                lore.add(Msg.color("&8ПКМ — тихий зов тёмной стороны…"));
            }
            meta.lore(lore);
            meta.setUnbreakable(true); // атрибутная неразрушимость
            meta.addEnchant(Enchantment.FIRE_ASPECT, 4, true); // облик огня IV + мерцание зачарования (в описании не показываем)
            // неразрушимость — ИМЕННО атрибутом предмета (ничего не ломается), не чарами
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of(dark ? "void_saber_dark" : "void_saber_light")); // модель из ресурспака
            meta.setCustomModelDataComponent(cmd);
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                    Keys.saberDamage, 6.0, AttributeModifier.Operation.ADD_NUMBER,
                    EquipmentSlotGroup.MAINHAND)); // 1 базовый + 6 = ровно 7 урона
            meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                    Keys.saberSpeed, -2.4, AttributeModifier.Operation.ADD_NUMBER,
                    EquipmentSlotGroup.MAINHAND));
            meta.getPersistentDataContainer().set(Keys.saberItem, PersistentDataType.BOOLEAN, true);
        });
        if (progressionHook != null) {
            progressionHook.enhanceSaber(owner, sword); // дерево прокачки: острота/бич/кара/облик огня по купленным уровням
        }
        return sword;
    }

    private String countdownText() {
        Duration left = Duration.between(LocalDateTime.now(), untilDate().atStartOfDay());
        if (left.isNegative()) return "время вышло";
        long days = left.toDays();
        long hours = left.minusDays(days).toHours();
        return days + " дн. " + hours + " ч.";
    }

    /** Выдаёт меч, если его нет в инвентаре, или обновляет таймер на месте. */
    public void ensureSaber(Player player) {
        if (eventOver()) return;
        String side = side(player);
        if (side.isEmpty()) return;
        boolean dark = side.equals("dark");
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (isSaber(item)) {
                player.getInventory().setItem(i, makeSaber(player, dark)); // свежий таймер
                return;
            }
        }
        player.getInventory().addItem(makeSaber(player, dark)).values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    /** Текст даты конца ивента (для /ivent status). */
    public String untilDateText() {
        return untilDate().toString();
    }

    /** Админ: принудительная сторона + клинок (старые клинки заменяются). */
    public void forceSide(Player player, boolean dark) {
        stripSabers(player);
        setSide(player, dark ? "dark" : "light");
        player.getPersistentDataContainer().remove(Keys.saberDecline);
        ensureSaber(player);
    }

    /** Админ: забрать все клинки, снять сторону и перерыв зова. */
    public void reset(Player player) {
        stripSabers(player);
        setSide(player, "");
        player.getPersistentDataContainer().remove(Keys.saberSide);
        player.getPersistentDataContainer().remove(Keys.saberDecline);
    }

    /** Держатель команды /ivent: сразу открыть выбор стороны (очистка ивентового пришествия). */
    public void purgeNow(Player player) {
        purgeIfExpired(player);
    }

    private void stripSabers(Player player) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            if (isSaber(player.getInventory().getItem(i))) player.getInventory().setItem(i, null);
        }
    }

    /** По окончании ивента мечи сгорают и стороны обнуляются. */
    private void purgeIfExpired(Player player) {
        if (!eventOver()) return;
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            if (isSaber(player.getInventory().getItem(i))) player.getInventory().setItem(i, null);
        }
        if (!side(player).isEmpty()) {
            setSide(player, "");
            player.sendMessage(Msg.color("&7Световой меч рассыпался прахом — ноябрь кончился."));
        }
    }

    // ---------- меню выбора ----------

    /** Меню: светлая или тёмная сторона (минутный выбор после захода). */
    public void openChoice(Player player) {
        Inventory inv = Bukkit.createInventory(new ChoiceHolder(), 27,
                Msg.color("&5&lИвент Недрочабрь"));
        inv.setItem(11, btn(Material.BLUE_CONCRETE, "&b&lСветлая сторона"));
        inv.setItem(15, btn(Material.RED_CONCRETE, "&c&lТёмная сторона",
                "&4Вернуться не получится."));
        player.openInventory(inv);
    }

    /** Меню-вызов: перейти на тёмную сторону? (только со светлой). */
    public void openDarkCall(Player player) {
        Inventory inv = Bukkit.createInventory(new SwitchHolder(), 27,
                Msg.color("&8Зов тёмной стороны"));
        inv.setItem(11, btn(Material.RED_STAINED_GLASS, "&c&lПринять тьму",
                "&7Синий клинок обратится в красный.",
                "&4Обратно на светлую сторону — никогда."));
        inv.setItem(15, btn(Material.LIME_STAINED_GLASS, "&a&lОтказаться",
                "&7Следующий зов только через 24 часа."));
        player.openInventory(inv);
    }

    private static ItemStack btn(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        item.editMeta(meta -> {
            meta.displayName(Msg.color(name));
            List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
            for (String line : lore) lines.add(Msg.color(line));
            meta.lore(lines);
        });
        return item;
    }

    // ---------- события ----------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            purgeIfExpired(player);
            if (eventOver()) return;
            if (side(player).isEmpty()) {
                openChoice(player); // через минуту после захода — выбор стороны
            } else {
                ensureSaber(player); // выбранному — меч обратно, если пропал
            }
        }, 60L * 20L);
        // и сразу на всякий случай: если меч потерялся между сессиями
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !side(player).isEmpty()) ensureSaber(player);
        }, 25L);
    }

    /**
     * По заявке Лёши: если взять в руку (переключить хотбар на слот с ним) уже
     * просроченный световой меч — он должен тут же исчезнуть, не дожидаясь
     * минутной метлы выше. Чистим ВСЕ клинки игрока, не только тот слот —
     * чтобы не оставлять «мёртвый» дубликат где-то ещё в инвентаре.
     */
    @EventHandler(ignoreCancelled = true)
    public void onHeld(org.bukkit.event.player.PlayerItemHeldEvent event) {
        if (!eventOver()) return;
        Player player = event.getPlayer();
        ItemStack newItem = player.getInventory().getItem(event.getNewSlot());
        if (!isSaber(newItem)) return;
        purgeIfExpired(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) ensureSaber(player);
        }, 20L);
    }

    /** Меч не падает при смерти — он переждёт тебя. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(this::isSaber);
    }

    /** Запрет выброса. */
    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isSaber(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            player_note(event.getPlayer(), "&cМеч нельзя выбросить — он твой до конца ноября.");
        }
    }

    /** Запрет зачарования (стол зачарований). */
    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (isSaber(event.getItem())) {
            event.setCancelled(true);
            player_note(event.getEnchanter(), "&cСветовой меч не принимает чужие чары.");
        }
    }

    /** Запрет наковальни (не докрутить чарами/именем). */
    @EventHandler(ignoreCancelled = true)
    public void onAnvil(PrepareAnvilEvent event) {
        if (isSaber(event.getInventory().getFirstItem())
                || isSaber(event.getInventory().getSecondItem())) {
            event.setResult(null);
        }
    }

    /** Контейнеры, в которые световой меч класть нельзя (сундуки, бочки, шалкеры, печи и т.д.). */
    private static final java.util.Set<org.bukkit.event.inventory.InventoryType> SABER_FORBIDDEN_CONTAINERS =
            java.util.EnumSet.of(
                    org.bukkit.event.inventory.InventoryType.CHEST,
                    org.bukkit.event.inventory.InventoryType.ENDER_CHEST,
                    org.bukkit.event.inventory.InventoryType.SHULKER_BOX,
                    org.bukkit.event.inventory.InventoryType.BARREL,
                    org.bukkit.event.inventory.InventoryType.DISPENSER,
                    org.bukkit.event.inventory.InventoryType.DROPPER,
                    org.bukkit.event.inventory.InventoryType.HOPPER,
                    org.bukkit.event.inventory.InventoryType.FURNACE,
                    org.bukkit.event.inventory.InventoryType.BLAST_FURNACE,
                    org.bukkit.event.inventory.InventoryType.SMOKER);

    /** Запрет класть световой меч в сундук/бочку/шалкер/печь и т.п. (клик). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onContainerClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!SABER_FORBIDDEN_CONTAINERS.contains(top.getType())) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        org.bukkit.event.inventory.InventoryAction action = event.getAction();
        boolean movesIntoContainer =
                // шифт-клик мечом из инвентаря игрока — улетит в контейнер
                (event.isShiftClick() && event.getClickedInventory() != null
                        && event.getClickedInventory().getType() == org.bukkit.event.inventory.InventoryType.PLAYER
                        && isSaber(current))
                // обычный клик по слоту контейнера, когда меч на курсоре — кладём
                || (event.getClickedInventory() == top && isSaber(cursor)
                        && (action == org.bukkit.event.inventory.InventoryAction.PLACE_ALL
                                || action == org.bukkit.event.inventory.InventoryAction.PLACE_ONE
                                || action == org.bukkit.event.inventory.InventoryAction.PLACE_SOME
                                || action == org.bukkit.event.inventory.InventoryAction.SWAP_WITH_CURSOR))
                // хоткей (1-9) переносит меч из хотбара прямо в слот контейнера
                || (event.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY
                        && event.getClickedInventory() == top
                        && isSaber(player.getInventory().getItem(event.getHotbarButton())));

        if (movesIntoContainer) {
            event.setCancelled(true);
            player_note(player, "&cСветовой меч нельзя положить в сундук или другой контейнер.");
        }
    }

    /** То же самое, но для перетаскивания мечом по нескольким слотам (drag). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onContainerDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!SABER_FORBIDDEN_CONTAINERS.contains(top.getType())) return;
        if (!isSaber(event.getOldCursor())) return;
        int topSize = top.getSize();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    player_note(player, "&cСветовой меч нельзя положить в сундук или другой контейнер.");
                }
                return;
            }
        }
    }

    /** Счётчик выстрелов лучом на игрока, для «каждый 5-й выстрел — молния». */
    private final java.util.Map<java.util.UUID, Integer> spitShotCount = new java.util.HashMap<>();
    private static final double BEAM_RANGE = 50.0;

    /**
     * Взмах мечом (даже по воздуху): раз в 5 секунд стреляет синим лучом вперёд.
     * Урон наносится мгновенно через рейтрейс (а не физическим снарядом), поэтому
     * бьёт гарантированно в то, что реально находится под прицелом, на дистанции до 50 блоков.
     */
    @EventHandler(ignoreCancelled = true)
    public void onSwing(org.bukkit.event.player.PlayerAnimationEvent event) {
        if (event.getAnimationType() != org.bukkit.event.player.PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        ItemStack offHand = player.getInventory().getItemInOffHand();
        // луч — только когда меч именно в офф-хенде (второй руке)
        if (!isSaber(offHand)) return;
        boolean dark = isDarkSaber(offHand);

        long now = System.currentTimeMillis();
        long last = spitCooldown.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < SPIT_COOLDOWN_MS) return;
        spitCooldown.put(player.getUniqueId(), now);

        int shotNumber = spitShotCount.merge(player.getUniqueId(), 1, Integer::sum);
        int lightningEvery = progressionHook != null ? Math.max(1, progressionHook.lightningEveryNShots(player)) : 5;
        boolean lightningShot = shotNumber % lightningEvery == 0;

        org.bukkit.Location eye = player.getEyeLocation();
        org.bukkit.util.Vector dir = eye.getDirection().normalize();
        org.bukkit.World world = player.getWorld();

        org.bukkit.util.RayTraceResult hit = world.rayTrace(
                eye, dir, BEAM_RANGE,
                org.bukkit.FluidCollisionMode.NEVER, true, 0.4,
                e -> e != player && e instanceof org.bukkit.entity.LivingEntity);

        org.bukkit.Location end = (hit != null)
                ? hit.getHitPosition().toLocation(world)
                : eye.clone().add(dir.clone().multiply(BEAM_RANGE));

        // луч из частиц от игрока до точки попадания/максимальной дальности:
        // тёмная сторона — красный, светлая — синий
        org.bukkit.Particle.DustOptions beamColor = dark
                ? new org.bukkit.Particle.DustOptions(org.bukkit.Color.fromRGB(220, 20, 20), 1.3f)
                : new org.bukkit.Particle.DustOptions(org.bukkit.Color.fromRGB(40, 110, 255), 1.3f);
        double length = eye.distance(end);
        org.bukkit.util.Vector step = dir.clone().multiply(0.3);
        org.bukkit.Location cursor = eye.clone();
        for (double d = 0; d < length; d += 0.3) {
            world.spawnParticle(org.bukkit.Particle.DUST, cursor, 1, 0, 0, 0, 0, beamColor);
            cursor.add(step);
        }

        world.playSound(eye, org.bukkit.Sound.ENTITY_GUARDIAN_ATTACK, 1f, 1.6f);

        if (hit != null && hit.getHitEntity() instanceof org.bukkit.entity.LivingEntity target) {
            double bonus = progressionHook != null ? progressionHook.beamDamageBonus(player) : 0.0;
            double damage = 7.0 + java.util.concurrent.ThreadLocalRandom.current().nextDouble() + bonus;
            boolean reflected = progressionHook != null && progressionHook.reflectBeamIfShielded(player, target, damage);
            if (!reflected) {
                target.damage(damage, player);
            }
        }

        // каждый 5-й выстрел — молния в конце луча (визуальный эффект, без поджога/урона от грозы)
        if (lightningShot) {
            world.strikeLightningEffect(end);
        }

        // уведомление в actionbar, когда способность снова будет готова
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                player_note(player, "&bЛуч меча перезарядился!");
            }
        }, SPIT_COOLDOWN_MS / 50L); // мс -> тики
    }

    /** ПКМ мечом: светлая сторона слышит зов тьмы; тёмная молчит навечно. */
    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action a = event.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        if (!isSaber(event.getItem())) return;
        Player player = event.getPlayer();
        event.setCancelled(true);
        String side = side(player);
        if (side.equals("dark")) {
            player_note(player, "&4Тёмная сторона не отпускает. Обратного пути нет.");
            return;
        }
        if (!side.equals("light")) return;
        long until = declinedUntil(player);
        if (until > System.currentTimeMillis()) {
            long hoursLeft = (until - System.currentTimeMillis() + 3_599_999L) / 3_600_000L;
            player_note(player, "&7Зов тёмной стороны умолк. Следующий — через &f" + hoursLeft + " ч.");
            return;
        }
        openDarkCall(player);
    }

    /** Меню выбора стороны нельзя закрыть даже ESC — переоткрываем, пока не выбрана сторона. */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChoiceHolder)) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (eventOver()) return;
        if (!side(player).isEmpty()) return; // сторона выбрана — меню больше не появляется
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && side(player).isEmpty()) openChoice(player);
        });
    }

    /** Клики по меню выбора/зова. */
    @EventHandler(ignoreCancelled = true)
    public void onMenuClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        boolean choice = holder instanceof ChoiceHolder;
        boolean sw = holder instanceof SwitchHolder;
        if (!choice && !sw) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();

        if (choice) {
            if (slot == 11) { // светлая
                setSide(player, "light");
                ensureSaber(player);
                player.closeInventory();
                player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
                player.sendMessage(Msg.color("&bСветлая сторона приняла тебя. Синий клинок в инвентаре."));
            } else if (slot == 15) { // тёмная
                setSide(player, "dark");
                ensureSaber(player);
                player.closeInventory();
                player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.4f);
                player.sendMessage(Msg.color("&cТёмная сторона приняла тебя. Красный клинок в инвентаре."));
            }
            return;
        }

        // зов тьмы
        if (slot == 11) { // принять тьму
            setSide(player, "dark");
            player.getPersistentDataContainer().remove(Keys.saberDecline);
            player.closeInventory();
            // заменить меч на месте
            for (int i = 0; i < player.getInventory().getSize(); i++) {
                if (isSaber(player.getInventory().getItem(i))) {
                    player.getInventory().setItem(i, makeSaber(player, true));
                }
            }
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.2f);
            player.sendMessage(Msg.color("&5Тьма обняла твой клинок. Теперь он красный — и навсегда."));
        } else if (slot == 15) { // отказ — 24 часа тишины
            player.getPersistentDataContainer().set(Keys.saberDecline, PersistentDataType.LONG,
                    System.currentTimeMillis() + declineCooldownMillis());
            player.closeInventory();
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_FIRE_EXTINGUISH, 0.8f, 1.0f);
            player.sendMessage(Msg.color("&7Ты отмахнулся от тьмы. Зов вернётся через 24 часа."));
        }
    }

    private static void player_note(Player player, String text) {
        player.sendActionBar(Msg.color(text));
    }
}
