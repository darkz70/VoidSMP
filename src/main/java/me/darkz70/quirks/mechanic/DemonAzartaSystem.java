package me.darkz70.quirks.mechanic;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.PlayerData;
import me.darkz70.quirks.Quirk;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Причуда «Демон Азарта» (секретная, выдаётся ТОЛЬКО /quirk set — см. {@link Quirk#DEMON}).
 * Все жесты требуют в руке «Око Азарта» ({@link #makeEye()} — переосмысленное Око Края,
 * текстура красного глаза из ресурспака):
 * <ul>
 *   <li>Shift+Q — меню способностей: остановка времени (игроков / игроков+мобов со 2 ур.),
 *       перемешать инвентарь выбранного игрока;</li>
 *   <li>Shift+ПКМ по игроку — предложить ему контракт: демон собирает в GUI, ЧТО он
 *       даёт и ЧТО забирает взамен (ресурс / атрибут игрока-или-предмета-в-руке /
 *       сердечки / вечный эффект / причуда), плюс может дописать условия текстом в чат
 *       (текст — только для атмосферы, не исполняется кодом). Игрок получает
 *       Принять/Отклонить; при согласии всё исполняется автоматически.</li>
 * </ul>
 */
public final class DemonAzartaSystem implements Listener {

    // ---------- баланс ----------

    private static final int TIME_STOP_SECONDS = 6;
    private static final long TIME_STOP_PLAYERS_CD = 90_000L;
    private static final long TIME_STOP_FULL_CD = 150_000L;
    private static final long SHUFFLE_CD = 45_000L;
    private static final long CONTRACT_CD = 30_000L;

    private static final Material[] RESOURCES = {
        Material.DIAMOND, Material.EMERALD, Material.NETHERITE_INGOT, Material.GOLD_INGOT,
        Material.IRON_INGOT, Material.DIAMOND_BLOCK, Material.NETHERITE_SCRAP,
        Material.ENCHANTED_GOLDEN_APPLE, Material.TOTEM_OF_UNDYING, Material.NETHER_STAR,
        Material.AMETHYST_SHARD, Material.ECHO_SHARD
    };

    private static final PotionEffectType[] GIFT_EFFECTS = {
        PotionEffectType.SPEED, PotionEffectType.STRENGTH, PotionEffectType.REGENERATION,
        PotionEffectType.RESISTANCE, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.WATER_BREATHING,
        PotionEffectType.NIGHT_VISION, PotionEffectType.JUMP_BOOST, PotionEffectType.HASTE,
        PotionEffectType.SATURATION, PotionEffectType.LUCK, PotionEffectType.SLOW_FALLING
    };

    private static final PotionEffectType[] CURSE_EFFECTS = {
        PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.MINING_FATIGUE,
        PotionEffectType.BLINDNESS, PotionEffectType.DARKNESS, PotionEffectType.HUNGER,
        PotionEffectType.NAUSEA, PotionEffectType.UNLUCK, PotionEffectType.POISON
    };

    private enum AttrKind {
        ATTACK_DAMAGE(Attribute.ATTACK_DAMAGE, "Сила атаки", 1.0, Material.IRON_SWORD),
        MOVEMENT_SPEED(Attribute.MOVEMENT_SPEED, "Скорость", 0.02, Material.SUGAR),
        ARMOR(Attribute.ARMOR, "Броня", 1.0, Material.IRON_CHESTPLATE),
        ARMOR_TOUGHNESS(Attribute.ARMOR_TOUGHNESS, "Прочность брони", 0.5, Material.DIAMOND_CHESTPLATE),
        ATTACK_SPEED(Attribute.ATTACK_SPEED, "Скорость атаки", 0.2, Material.FEATHER),
        LUCK(Attribute.LUCK, "Удача", 1.0, Material.EMERALD),
        KNOCKBACK_RESISTANCE(Attribute.KNOCKBACK_RESISTANCE, "Стойкость к отбросу", 0.1, Material.SLIME_BALL);

        final Attribute attribute;
        final String display;
        final double perTier;
        final Material icon;

        AttrKind(Attribute attribute, String display, double perTier, Material icon) {
            this.attribute = attribute;
            this.display = display;
            this.perTier = perTier;
            this.icon = icon;
        }
    }

    private enum ClauseType {
        RESOURCE("Ресурс"), ATTRIBUTE("Атрибут"), HEARTS("Сердечки"), EFFECT("Эффект"), QUIRK("Причуда");

        final String display;

        ClauseType(String display) {
            this.display = display;
        }
    }

    /** Одна строка контракта — либо «демон даёт», либо «игрок даёт взамен», в зависимости от колонки. */
    private static final class Clause {
        final ClauseType type;
        boolean enabled = false;
        Material material;
        int amount = 1;
        AttrKind attrKind;
        boolean onItem = false;
        int tier = 1;
        PotionEffectType effect;
        int amplifier = 1;
        Quirk quirk;
        int quirkLevel = 1;

        Clause(ClauseType type) {
            this.type = type;
        }
    }

    private static final class Contract {
        final UUID id = UUID.randomUUID();
        final UUID demonId;
        final UUID targetId;
        final Clause[] demonGives = new Clause[ClauseType.values().length];
        final Clause[] playerGives = new Clause[ClauseType.values().length];
        String freeText;

        Contract(UUID demonId, UUID targetId) {
            this.demonId = demonId;
            this.targetId = targetId;
            for (ClauseType t : ClauseType.values()) {
                demonGives[t.ordinal()] = new Clause(t);
                playerGives[t.ordinal()] = new Clause(t);
            }
        }
    }

    private final VoidQuirksPlugin plugin;

    /** Сколько ещё миллисекунд игрок заморожен (0/отсутствие — не заморожен). */
    private final Map<UUID, Long> frozenUntil = new ConcurrentHashMap<>();
    private int mobFreezeRefCount = 0;
    private final Set<UUID> aiDisabledEntities = ConcurrentHashMap.newKeySet();

    /** Черновики контрактов, которые демон ещё собирает (не отправлены). */
    private final Map<UUID, Contract> drafts = new HashMap<>();
    /** Отправленные, ожидающие решения цели (ключ — UUID цели). */
    private final Map<UUID, Contract> pending = new HashMap<>();
    /** Ожидание текста контракта в чат: демон → черновик, который дополняем. */
    private final Map<UUID, UUID> awaitingText = new HashMap<>(); // demonId -> не используется напрямую, маркер

    public DemonAzartaSystem(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // ---------- предмет ----------

    public static ItemStack makeEye() {
        ItemStack item = new ItemStack(Material.ENDER_EYE);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&4&lОко Азарта"));
            meta.lore(List.of(
                    Msg.color("&7Багровый глаз, похищенный у самого демона азарта."),
                    Msg.color("&eShift+Q&7 — меню способностей (остановка времени, "),
                    Msg.color("&7перемешать инвентарь игрока)."),
                    Msg.color("&eShift+ПКМ по игроку&7 — предложить контракт."),
                    Msg.color("&8Работает только у носителя причуды «Демон Азарта».")));
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("demon_red_eye"));
            meta.setCustomModelDataComponent(cmd);
            meta.getPersistentDataContainer().set(Keys.demonEye, PersistentDataType.BOOLEAN, true);
        });
        return item;
    }

    public static boolean isEye(ItemStack item) {
        return item != null && item.getType() == Material.ENDER_EYE && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(Keys.demonEye);
    }

    private boolean hasQuirk(Player player) {
        return plugin.quirks().levelOf(player, Quirk.DEMON) > 0;
    }

    private boolean canUse(Player player) {
        return hasQuirk(player) && isEye(player.getInventory().getItemInMainHand());
    }

    // ---------- жесты ----------

    @EventHandler(priority = EventPriority.NORMAL)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (!isEye(item)) return;
        event.setCancelled(true); // Око слишком ценное, чтобы терять его через Q
        Player player = event.getPlayer();
        if (!player.isSneaking()) return;
        if (!hasQuirk(player)) {
            player.sendMessage(Msg.color("&8≈ &7Это Око не реагирует на тебя…"));
            return;
        }
        if (isFrozen(player.getUniqueId())) return;
        openMenu(player);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Player target)) return;
        Player demon = event.getPlayer();
        if (!demon.isSneaking()) return;
        if (!isEye(demon.getInventory().getItemInMainHand())) return;
        // жест наш — дальше ВСЕГДА даём игроку понятную причину, если ничего не произошло
        // (раньше некоторые ветки молчали, из-за чего жест выглядел «не работает»)
        event.setCancelled(true);
        if (!hasQuirk(demon)) {
            demon.sendMessage(Msg.color("&8≈ &7Это Око не реагирует на тебя…"));
            return;
        }
        if (target.getUniqueId().equals(demon.getUniqueId())) {
            demon.sendMessage(Msg.color("&8≈ &7Нельзя заключить контракт с самим собой."));
            return;
        }
        if (isFrozen(demon.getUniqueId())) {
            demon.sendMessage(Msg.color("&8≈ &7Ты сам заморожен временем — подожди."));
            return;
        }
        long left = me.darkz70.quirks.util.ScanUtil.remaining(demon.getUniqueId(), "demon-contract", CONTRACT_CD);
        if (left > 0) {
            demon.sendMessage(Msg.color("&8≈ &7Контракт ещё перезаряжается: &f"
                    + (left / 1000 + 1) + " сек."));
            return;
        }
        me.darkz70.quirks.util.ScanUtil.tryUse(demon.getUniqueId(), "demon-contract", CONTRACT_CD);
        openBuilder(demon, target);
    }

    // ================= МЕНЮ СПОСОБНОСТЕЙ =================

    private record MenuHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 27, Msg.color("&4&lДемон Азарта"));
        }
    }

    private void openMenu(Player player) {
        int level = plugin.quirks().levelOf(player, Quirk.DEMON);
        Inventory inv = new MenuHolder().getInventory();

        inv.setItem(10, button(Material.CLOCK, "&b&lОстановка времени &7(игроки)",
                "&7Замораживает всех игроков на сервере",
                "&7(кроме тебя) на &f" + TIME_STOP_SECONDS + " сек.",
                "&8Перезарядка: " + (TIME_STOP_PLAYERS_CD / 1000) + " сек."));

        if (level >= 2) {
            inv.setItem(12, button(Material.NETHER_STAR, "&5&lПолная остановка времени &7(+мобы)",
                    "&7Замораживает ВСЕХ игроков и мобов",
                    "&7на сервере на &f" + TIME_STOP_SECONDS + " сек.",
                    "&8Перезарядка: " + (TIME_STOP_FULL_CD / 1000) + " сек."));
        } else {
            inv.setItem(12, button(Material.BARRIER, "&8Полная остановка времени",
                    "&7Нужен &f2 ур.&7 причуды «Демон Азарта»."));
        }

        inv.setItem(14, button(Material.ENDER_CHEST, "&e&lПеремешать инвентарь",
                "&7Случайно перемешивает предметы",
                "&7в инвентаре выбранного игрока.",
                "&8Перезарядка: " + (SHUFFLE_CD / 1000) + " сек."));

        inv.setItem(16, button(Material.WRITABLE_BOOK, "&d&lКонтракт",
                "&7Shift+ПКМ по игроку (с Оком в руке)",
                "&7предлагает ему сделку: ты решаешь,",
                "&7что даёшь и что забираешь взамен."));

        inv.setItem(22, button(Material.ARROW, "&7Закрыть"));

        player.openInventory(inv);
    }

    private void handleMenuClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getRawSlot()) {
            case 10 -> {
                if (isFrozen(player.getUniqueId())) return;
                if (!me.darkz70.quirks.util.ScanUtil.tryUse(player.getUniqueId(), "demon-timestop", TIME_STOP_PLAYERS_CD)) {
                    player.sendMessage(Msg.color("&8≈ &7Способность ещё перезаряжается."));
                    return;
                }
                player.closeInventory();
                activateTimeStop(player, false);
            }
            case 12 -> {
                if (plugin.quirks().levelOf(player, Quirk.DEMON) < 2) return;
                if (isFrozen(player.getUniqueId())) return;
                if (!me.darkz70.quirks.util.ScanUtil.tryUse(player.getUniqueId(), "demon-timestop-full", TIME_STOP_FULL_CD)) {
                    player.sendMessage(Msg.color("&8≈ &7Способность ещё перезаряжается."));
                    return;
                }
                player.closeInventory();
                activateTimeStop(player, true);
            }
            case 14 -> {
                if (isFrozen(player.getUniqueId())) return;
                if (!me.darkz70.quirks.util.ScanUtil.tryUse(player.getUniqueId(), "demon-shuffle-open", 500)) return;
                openTargetPicker(player);
            }
            case 22 -> player.closeInventory();
            default -> { }
        }
    }

    // ================= ПЕРЕМЕШАТЬ ИНВЕНТАРЬ =================

    private record PickHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 54, Msg.color("&eКого перемешать?"));
        }
    }

    private void openTargetPicker(Player demon) {
        Inventory inv = new PickHolder().getInventory();
        int slot = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (slot >= 54) break;
            if (online.getUniqueId().equals(demon.getUniqueId())) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(SkullMeta.class, meta -> {
                meta.setOwningPlayer(online);
                meta.displayName(Msg.color("&e" + online.getName()));
                meta.lore(List.of(Msg.color("&7Клик — перемешать его инвентарь")));
            });
            inv.setItem(slot++, head);
        }
        if (slot == 0) {
            inv.setItem(22, button(Material.BARRIER, "&7Никого нет онлайн"));
        }
        demon.openInventory(inv);
    }

    private void handlePickClick(InventoryClickEvent event, Player demon) {
        event.setCancelled(true);
        if (isFrozen(demon.getUniqueId())) {
            demon.closeInventory();
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;
        if (!(clicked.getItemMeta() instanceof SkullMeta skull) || skull.getOwnerProfile() == null) return;
        Player target = Bukkit.getPlayer(skull.getOwnerProfile().getUniqueId());
        if (target == null) {
            Msg.send(demon, "target-offline");
            return;
        }
        if (!me.darkz70.quirks.util.ScanUtil.tryUse(demon.getUniqueId(), "demon-shuffle", SHUFFLE_CD)) {
            demon.sendMessage(Msg.color("&8≈ &7Способность ещё перезаряжается."));
            return;
        }
        demon.closeInventory();
        shuffleInventory(demon, target);
    }

    private void shuffleInventory(Player demon, Player target) {
        ItemStack[] contents = target.getInventory().getStorageContents();
        List<ItemStack> list = new ArrayList<>(Arrays.asList(contents));
        java.util.Collections.shuffle(list);
        target.getInventory().setStorageContents(list.toArray(new ItemStack[0]));

        target.sendMessage(Msg.color("&4&l✦ &7Демон азарта вмешался — твой инвентарь перемешан!"));
        target.playSound(target.getLocation(), Sound.ENTITY_SHULKER_TELEPORT, 0.8f, 0.6f);
        target.getWorld().spawnParticle(Particle.SQUID_INK, target.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.02);
        demon.sendMessage(Msg.color("&8≈ &7Инвентарь &f" + target.getName() + "&7 перемешан."));
    }

    // ================= ОСТАНОВКА ВРЕМЕНИ =================

    public boolean isFrozen(UUID id) {
        Long until = frozenUntil.get(id);
        return until != null && until > System.currentTimeMillis();
    }

    private void activateTimeStop(Player initiator, boolean includeMobs) {
        long until = System.currentTimeMillis() + TIME_STOP_SECONDS * 1000L;
        List<Player> targets = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getUniqueId().equals(initiator.getUniqueId())) continue;
            frozenUntil.merge(p.getUniqueId(), until, Math::max);
            targets.add(p);
        }

        Component main = Msg.color("&4&lВРЕМЯ ОСТАНОВЛЕНО");
        Component sub = Msg.color("&7Демон азарта замер мир вокруг тебя…");
        Title.Times times = Title.Times.times(java.time.Duration.ofMillis(300),
                java.time.Duration.ofSeconds(TIME_STOP_SECONDS), java.time.Duration.ofMillis(500));
        for (Player p : targets) {
            p.showTitle(Title.title(main, sub, times));
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.4f);
        }
        initiator.sendMessage(Msg.color("&4&l✦ &7Время остановлено на &f" + TIME_STOP_SECONDS + " сек."
                + (includeMobs ? " &7(игроки &f+&7 мобы)" : " &7(только игроки)")));
        initiator.playSound(initiator.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.8f);

        if (includeMobs) {
            if (mobFreezeRefCount == 0) {
                for (World w : Bukkit.getWorlds()) {
                    for (LivingEntity le : w.getLivingEntities()) {
                        if (le instanceof Player) continue;
                        if (le.hasAI()) {
                            le.setAI(false);
                            aiDisabledEntities.add(le.getUniqueId());
                        }
                    }
                }
            }
            mobFreezeRefCount++;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                mobFreezeRefCount = Math.max(0, mobFreezeRefCount - 1);
                if (mobFreezeRefCount == 0) {
                    for (UUID id : aiDisabledEntities) {
                        Entity e = Bukkit.getEntity(id);
                        if (e instanceof LivingEntity le && le.isValid()) le.setAI(true);
                    }
                    aiDisabledEntities.clear();
                }
            }, TIME_STOP_SECONDS * 20L);
        }

        new BukkitRunnable() {
            int ticks = TIME_STOP_SECONDS * 20;

            @Override
            public void run() {
                ticks -= 5;
                long now = System.currentTimeMillis();
                for (Player p : targets) {
                    if (!p.isOnline()) continue;
                    Long u = frozenUntil.get(p.getUniqueId());
                    if (u == null || u <= now) continue;
                    p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0),
                            10, 0.3, 0.6, 0.3, 0.01);
                    p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation(), 4, 0.25, 0.1, 0.25, 0.01);
                }
                if (ticks <= 0) {
                    for (Player p : targets) {
                        Long u = frozenUntil.get(p.getUniqueId());
                        if (u != null && u <= now) {
                            frozenUntil.remove(p.getUniqueId());
                            if (p.isOnline()) {
                                p.sendMessage(Msg.color("&7Время снова идёт…"));
                                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.0f);
                            }
                        }
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 5L, 5L);
    }

    // ---------- блокировки действий замороженных ----------

    @EventHandler(ignoreCancelled = true)
    public void onFreezeMove(PlayerMoveEvent event) {
        if (frozenUntil.isEmpty()) return;
        Player p = event.getPlayer();
        if (!isFrozen(p.getUniqueId())) return;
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
    public void onFreezeBreak(BlockBreakEvent event) {
        if (isFrozen(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFreezePlace(BlockPlaceEvent event) {
        if (isFrozen(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFreezeInteract(PlayerInteractEvent event) {
        if (isFrozen(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFreezeConsume(PlayerItemConsumeEvent event) {
        if (isFrozen(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFreezeDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker && isFrozen(attacker.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFreezeVictim(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim && isFrozen(victim.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFreezeInvOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player p && isFrozen(p.getUniqueId())
                && !(event.getInventory().getHolder() instanceof MenuHolder)) {
            event.setCancelled(true);
        }
    }

    // ================= КОНТРАКТ =================

    private final class BuilderHolder implements InventoryHolder {
        final Contract contract;
        Inventory inv;

        BuilderHolder(Contract contract) {
            this.contract = contract;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final class ReviewHolder implements InventoryHolder {
        final Contract contract;
        Inventory inv;

        ReviewHolder(Contract contract) {
            this.contract = contract;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private void openBuilder(Player demon, Player target) {
        Contract contract = new Contract(demon.getUniqueId(), target.getUniqueId());
        drafts.put(demon.getUniqueId(), contract);
        BuilderHolder holder = new BuilderHolder(contract);
        holder.inv = Bukkit.createInventory(holder, 54, Msg.color("&4Контракт с &f" + target.getName()));
        redrawContract(holder.inv, contract, true, demon.getName(), target.getName());
        demon.openInventory(holder.inv);
    }

    private void redrawContract(Inventory inv, Contract c, boolean builderView, String demonName, String otherName) {
        inv.clear();
        ItemStack filler = button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 54; i++) inv.setItem(i, filler);

        if (builderView) {
            inv.setItem(0, button(Material.WRITABLE_BOOK, "&f✍ Добавить текст",
                    "&7Дописать условия контракта словами",
                    "&8(только для атмосферы — не исполняется)"));
            inv.setItem(6, button(Material.BARRIER, "&c❌ Отменить"));
            inv.setItem(8, button(Material.EMERALD_BLOCK, "&a✅ Отправить"));
            ItemStack targetInfo = new ItemStack(Material.PLAYER_HEAD);
            Player other = Bukkit.getPlayer(c.targetId);
            targetInfo.editMeta(SkullMeta.class, meta -> {
                if (other != null) meta.setOwningPlayer(other);
                meta.displayName(Msg.color("&fЦель: &e" + otherName));
            });
            inv.setItem(3, targetInfo);
            if (c.freeText != null && !c.freeText.isBlank()) {
                inv.setItem(5, button(Material.PAPER, "&f📜 Текст контракта", wrapText(c.freeText)));
            }
        } else {
            inv.setItem(0, button(Material.BARRIER, "&c❌ Отклонить"));
            inv.setItem(8, button(Material.EMERALD_BLOCK, "&a✅ Принять"));
            ItemStack fromInfo = new ItemStack(Material.PLAYER_HEAD);
            Player demon = Bukkit.getPlayer(c.demonId);
            fromInfo.editMeta(SkullMeta.class, meta -> {
                if (demon != null) meta.setOwningPlayer(demon);
                meta.displayName(Msg.color("&fОт: &4" + demonName));
            });
            inv.setItem(3, fromInfo);
            if (c.freeText != null && !c.freeText.isBlank()) {
                inv.setItem(5, button(Material.PAPER, "&f📜 Текст контракта", wrapText(c.freeText)));
            }
        }
        inv.setItem(1, button(Material.NETHER_STAR, "&4ДЕМОН ДАЁТ"));
        inv.setItem(4, button(Material.SPECTRAL_ARROW, "&f⇄"));
        inv.setItem(7, button(Material.CHEST, "&eИГРОК ДАЁТ"));

        for (ClauseType type : ClauseType.values()) {
            int row = type.ordinal() + 1;
            inv.setItem(row * 9 + 4, button(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "&7— " + type.display + " —"));
            inv.setItem(row * 9 + 1, renderClause(c.demonGives[type.ordinal()], true, builderView));
            inv.setItem(row * 9 + 7, renderClause(c.playerGives[type.ordinal()], false, builderView));
        }
    }

    private String[] wrapText(String text) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            if (cur.length() + word.length() > 28) {
                lines.add("&7" + cur);
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(word);
        }
        if (cur.length() > 0) lines.add("&7" + cur);
        return lines.toArray(new String[0]);
    }

    private ItemStack renderClause(Clause c, boolean giftSide, boolean interactive) {
        if (!c.enabled) {
            ItemStack item = button(Material.GRAY_DYE, "&8— " + c.type.display + ": не участвует —",
                    interactive ? "&eЛКМ — включить" : "&8Не участвует в контракте");
            return item;
        }
        String sign = giftSide ? "&a+" : "&c−";
        return switch (c.type) {
            case RESOURCE -> {
                ItemStack item = new ItemStack(c.material, Math.max(1, Math.min(64, c.amount)));
                item.editMeta(meta -> meta.displayName(Msg.color(sign + c.amount + "x ")
                        .append(Component.translatable(new ItemStack(c.material)))));
                if (interactive) lore(item, "&eЛКМ — сменить ресурс", "&aПКМ +1 &7(Shift+ПКМ −1)", "&cShift+ЛКМ — выключить");
                yield item;
            }
            case ATTRIBUTE -> {
                double value = c.attrKind.perTier * c.tier;
                ItemStack item = button(c.attrKind.icon, sign + fmt(value) + " " + c.attrKind.display
                        + " &7(" + (c.onItem ? "предмет в руке" : "сам игрок") + ")");
                if (interactive) {
                    lore(item, "&eЛКМ — сменить атрибут/цель", "&aПКМ +ур. &7(Shift+ПКМ −ур.)",
                            "&cShift+ЛКМ — выключить");
                }
                yield item;
            }
            case HEARTS -> {
                ItemStack item = button(Material.GOLDEN_APPLE, sign + c.amount + " \u2764 сердец(а)");
                if (interactive) lore(item, "&aПКМ +1 &7(Shift+ПКМ −1)", "&cShift+ЛКМ — выключить");
                yield item;
            }
            case EFFECT -> {
                ItemStack item = button(Material.POTION, (giftSide ? "&a" : "&c") + effectName(c.effect)
                        + " &7ур." + c.amplifier + " &8(навсегда)");
                if (interactive) {
                    lore(item, "&eЛКМ — сменить эффект", "&aПКМ +ур. &7(Shift+ПКМ −ур.)",
                            "&cShift+ЛКМ — выключить");
                }
                yield item;
            }
            case QUIRK -> {
                if (giftSide) {
                    ItemStack item = button(Material.ECHO_SHARD, "&aДаёт причуду: &d"
                            + (c.quirk == null ? "?" : c.quirk.display()) + " &7ур. " + c.quirkLevel);
                    if (interactive) {
                        lore(item, "&eЛКМ — сменить причуду", "&aПКМ +ур. &7(Shift+ПКМ −ур.)",
                                "&cShift+ЛКМ — выключить");
                    }
                    yield item;
                } else {
                    ItemStack item = button(Material.ECHO_SHARD, "&cЗаберёт причуду: &d"
                            + (c.quirk == null ? "&7(нет доступных)" : c.quirk.display()));
                    if (interactive) lore(item, "&eЛКМ — сменить причуду", "&cShift+ЛКМ — выключить");
                    yield item;
                }
            }
        };
    }

    private static String fmt(double v) {
        if (v == Math.floor(v)) return String.valueOf((int) v);
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private static String effectName(PotionEffectType type) {
        if (type == null) return "?";
        return switch (type.getKey().getKey()) {
            case "speed" -> "Скорость";
            case "strength" -> "Сила";
            case "regeneration" -> "Регенерация";
            case "resistance" -> "Стойкость";
            case "fire_resistance" -> "Огнестойкость";
            case "water_breathing" -> "Водное дыхание";
            case "night_vision" -> "Ночное зрение";
            case "jump_boost" -> "Прыгучесть";
            case "haste" -> "Спешка";
            case "saturation" -> "Сытость";
            case "luck" -> "Удача";
            case "slow_falling" -> "Плавное падение";
            case "slowness" -> "Медлительность";
            case "weakness" -> "Слабость";
            case "mining_fatigue" -> "Усталость";
            case "blindness" -> "Слепота";
            case "darkness" -> "Тьма";
            case "hunger" -> "Голод";
            case "nausea" -> "Тошнота";
            case "unluck" -> "Неудача";
            case "poison" -> "Яд";
            default -> type.getKey().getKey();
        };
    }

    private List<Quirk> grantableQuirks() {
        List<Quirk> list = new ArrayList<>();
        for (Quirk q : Quirk.values()) {
            if (q == Quirk.ADMIN || q == Quirk.ADMIN_PRO || q == Quirk.ADMIN_MAG || q == Quirk.DEMON) continue;
            list.add(q);
        }
        return list;
    }

    private List<Quirk> heldQuirks(UUID targetId) {
        Player target = Bukkit.getPlayer(targetId);
        if (target == null) return List.of();
        PlayerData data = plugin.quirks().data(target);
        if (data == null) return List.of();
        List<Quirk> list = new ArrayList<>();
        for (var entry : data.entries()) {
            Quirk q = entry.getKey();
            if (q == Quirk.ADMIN || q == Quirk.ADMIN_PRO || q == Quirk.ADMIN_MAG || q == Quirk.DEMON) continue;
            list.add(q);
        }
        list.sort(Comparator.comparing(Quirk::display));
        return list;
    }

    private void initDefault(Clause c, boolean giftSide, UUID targetId) {
        switch (c.type) {
            case RESOURCE -> { c.material = RESOURCES[0]; c.amount = 1; }
            case ATTRIBUTE -> { c.attrKind = AttrKind.values()[0]; c.onItem = false; c.tier = 1; }
            case HEARTS -> c.amount = 1;
            case EFFECT -> {
                PotionEffectType[] pool = giftSide ? GIFT_EFFECTS : CURSE_EFFECTS;
                c.effect = pool[0];
                c.amplifier = 1;
            }
            case QUIRK -> {
                if (giftSide) {
                    List<Quirk> pool = grantableQuirks();
                    c.quirk = pool.isEmpty() ? null : pool.get(0);
                    c.quirkLevel = 1;
                } else {
                    List<Quirk> held = heldQuirks(targetId);
                    if (held.isEmpty()) { c.enabled = false; return; }
                    c.quirk = held.get(0);
                }
            }
        }
        c.enabled = true;
    }

    private void advanceVariant(Clause c, boolean giftSide, UUID targetId) {
        switch (c.type) {
            case RESOURCE -> {
                int idx = indexOf(RESOURCES, c.material);
                c.material = RESOURCES[(idx + 1) % RESOURCES.length];
            }
            case ATTRIBUTE -> {
                AttrKind[] kinds = AttrKind.values();
                int combined = c.attrKind.ordinal() * 2 + (c.onItem ? 1 : 0);
                combined = (combined + 1) % (kinds.length * 2);
                c.attrKind = kinds[combined / 2];
                c.onItem = combined % 2 == 1;
            }
            case HEARTS -> { /* без вариантов */ }
            case EFFECT -> {
                PotionEffectType[] pool = giftSide ? GIFT_EFFECTS : CURSE_EFFECTS;
                int idx = indexOf(pool, c.effect);
                c.effect = pool[(idx + 1) % pool.length];
            }
            case QUIRK -> {
                if (giftSide) {
                    List<Quirk> pool = grantableQuirks();
                    int idx = Math.max(0, pool.indexOf(c.quirk));
                    c.quirk = pool.get((idx + 1) % pool.size());
                } else {
                    List<Quirk> held = heldQuirks(targetId);
                    if (held.isEmpty()) { c.quirk = null; return; }
                    int idx = Math.max(0, held.indexOf(c.quirk));
                    c.quirk = held.get((idx + 1) % held.size());
                }
            }
        }
    }

    private static int indexOf(Material[] arr, Material value) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == value) return i;
        return 0;
    }

    private static int indexOf(PotionEffectType[] arr, PotionEffectType value) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == value) return i;
        return 0;
    }

    private void increase(Clause c) {
        switch (c.type) {
            case RESOURCE -> c.amount = Math.min(64, c.amount + 1);
            case ATTRIBUTE -> c.tier = Math.min(5, c.tier + 1);
            case HEARTS -> c.amount = Math.min(10, c.amount + 1);
            case EFFECT -> c.amplifier = Math.min(3, c.amplifier + 1);
            case QUIRK -> c.quirkLevel = Math.min(3, c.quirkLevel + 1);
        }
    }

    private void decrease(Clause c) {
        switch (c.type) {
            case RESOURCE -> c.amount = Math.max(1, c.amount - 1);
            case ATTRIBUTE -> c.tier = Math.max(1, c.tier - 1);
            case HEARTS -> c.amount = Math.max(1, c.amount - 1);
            case EFFECT -> c.amplifier = Math.max(1, c.amplifier - 1);
            case QUIRK -> c.quirkLevel = Math.max(1, c.quirkLevel - 1);
        }
    }

    private void handleBuilderClick(InventoryClickEvent event, Player demon, BuilderHolder holder) {
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54) return;
        Contract c = holder.contract;

        if (slot == 6) {
            drafts.remove(demon.getUniqueId());
            demon.closeInventory();
            demon.sendMessage(Msg.color("&8≈ &7Контракт отменён."));
            return;
        }
        if (slot == 8) {
            sendContract(demon, c);
            return;
        }
        if (slot == 0) {
            beginFreeText(demon, c);
            return;
        }
        int row = slot / 9;
        int col = slot % 9;
        if (row < 1 || row > ClauseType.values().length) return;
        if (col != 1 && col != 7) return;
        ClauseType type = ClauseType.values()[row - 1];
        boolean giftSide = col == 1;
        Clause clause = giftSide ? c.demonGives[type.ordinal()] : c.playerGives[type.ordinal()];
        ClickType click = event.getClick();
        if (click == ClickType.SHIFT_LEFT) {
            clause.enabled = false;
        } else if (click == ClickType.LEFT) {
            if (!clause.enabled) {
                initDefault(clause, giftSide, c.targetId);
                if (!clause.enabled && type == ClauseType.QUIRK && !giftSide) {
                    demon.sendMessage(Msg.color("&8≈ &7У игрока нет причуд, которые можно забрать."));
                }
            } else {
                advanceVariant(clause, giftSide, c.targetId);
            }
        } else if (click == ClickType.RIGHT) {
            if (clause.enabled) increase(clause);
        } else if (click == ClickType.SHIFT_RIGHT) {
            if (clause.enabled) decrease(clause);
        }
        redrawContract(holder.inv, c, true, demon.getName(),
                Bukkit.getPlayer(c.targetId) != null ? Bukkit.getPlayer(c.targetId).getName() : "???");
    }

    private void beginFreeText(Player demon, Contract c) {
        demon.closeInventory();
        awaitingText.put(demon.getUniqueId(), c.id);
        demon.sendMessage(Msg.color("&eНапиши в чат текст условий контракта (или «отмена»):"));
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player demon = event.getPlayer();
        UUID contractId = awaitingText.remove(demon.getUniqueId());
        if (contractId == null) return;
        event.setCancelled(true);
        Contract draft = drafts.get(demon.getUniqueId());
        if (draft == null || !draft.id.equals(contractId)) return;
        String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!text.equalsIgnoreCase("отмена")) {
                draft.freeText = text.length() > 200 ? text.substring(0, 200) : text;
            }
            BuilderHolder holder = new BuilderHolder(draft);
            holder.inv = Bukkit.createInventory(holder, 54,
                    Msg.color("&4Контракт с &f" + nameOrQuestion(draft.targetId)));
            redrawContract(holder.inv, draft, true, demon.getName(), nameOrQuestion(draft.targetId));
            demon.openInventory(holder.inv);
        });
    }

    private static String nameOrQuestion(UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p != null ? p.getName() : "???";
    }

    private void sendContract(Player demon, Contract c) {
        boolean anyClause = false;
        for (Clause cl : c.demonGives) if (cl.enabled) anyClause = true;
        for (Clause cl : c.playerGives) if (cl.enabled) anyClause = true;
        if (!anyClause && (c.freeText == null || c.freeText.isBlank())) {
            demon.sendMessage(Msg.color("&c✖ Контракт пуст — добавь хотя бы одно условие."));
            return;
        }
        Player target = Bukkit.getPlayer(c.targetId);
        if (target == null) {
            demon.sendMessage(Msg.color("&c✖ Игрок вышел — контракт отменён."));
            drafts.remove(demon.getUniqueId());
            demon.closeInventory();
            return;
        }
        drafts.remove(demon.getUniqueId());
        pending.put(c.targetId, c);
        demon.closeInventory();
        demon.sendMessage(Msg.color("&a✔ Контракт отправлен &f" + target.getName() + "&a."));
        openReview(target, c, demon.getName());
    }

    private void openReview(Player target, Contract c, String demonName) {
        ReviewHolder holder = new ReviewHolder(c);
        holder.inv = Bukkit.createInventory(holder, 54, Msg.color("&4Контракт от &f" + demonName));
        redrawContract(holder.inv, c, false, demonName, target.getName());
        target.sendMessage(Msg.color("&4&l✦ &7Демон азарта предлагает тебе контракт!"));
        target.playSound(target.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.5f, 0.7f);
        target.openInventory(holder.inv);
    }

    private void handleReviewClick(InventoryClickEvent event, Player target, ReviewHolder holder) {
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot == 0) {
            pending.remove(holder.contract.targetId);
            target.closeInventory();
            target.sendMessage(Msg.color("&7Контракт отклонён."));
            Player demon = Bukkit.getPlayer(holder.contract.demonId);
            if (demon != null) demon.sendMessage(Msg.color("&7" + target.getName() + " отклонил контракт."));
        } else if (slot == 8) {
            pending.remove(holder.contract.targetId);
            target.closeInventory();
            applyContract(holder.contract);
        }
    }

    @EventHandler
    public void onCloseReview(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ReviewHolder rh)) return;
        if (pending.get(rh.contract.targetId) != rh.contract) return; // уже решено (accept/decline)
        pending.remove(rh.contract.targetId);
        Player demon = Bukkit.getPlayer(rh.contract.demonId);
        if (demon != null) {
            demon.sendMessage(Msg.color("&7" + nameOrQuestion(rh.contract.targetId)
                    + " закрыл меню — контракт отклонён."));
        }
    }

    // ---------- исполнение контракта ----------

    private void applyContract(Contract c) {
        Player target = Bukkit.getPlayer(c.targetId);
        if (target == null) return;
        Player demon = Bukkit.getPlayer(c.demonId);

        for (Clause cost : c.playerGives) {
            if (!cost.enabled) continue;
            if (cost.type == ClauseType.RESOURCE
                    && !target.getInventory().containsAtLeast(new ItemStack(cost.material), cost.amount)) {
                fail(target, demon, "у игрока не хватает ресурса для контракта");
                return;
            }
            if (cost.type == ClauseType.QUIRK
                    && (cost.quirk == null || plugin.quirks().levelOf(target, cost.quirk) <= 0)) {
                fail(target, demon, "у игрока больше нет нужной причуды");
                return;
            }
        }

        for (Clause gift : c.demonGives) {
            if (gift.enabled) applyGift(target, gift);
        }
        for (Clause cost : c.playerGives) {
            if (cost.enabled) applyCost(target, demon, cost);
        }

        target.sendMessage(Msg.color("&a✔ Контракт исполнен!"));
        target.playSound(target.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.4f, 1.3f);
        if (demon != null) demon.sendMessage(Msg.color("&a✔ " + target.getName() + " принял контракт."));
    }

    private void fail(Player target, Player demon, String reason) {
        target.sendMessage(Msg.color("&c✖ Контракт не исполнен: &7" + reason + "."));
        if (demon != null) demon.sendMessage(Msg.color("&c✖ Контракт с " + target.getName()
                + " не исполнен: &7" + reason + "."));
    }

    private void applyGift(Player target, Clause g) {
        switch (g.type) {
            case RESOURCE -> giveOrDrop(target, new ItemStack(g.material, g.amount));
            case ATTRIBUTE -> applyAttribute(target, g, true);
            case HEARTS -> addHearts(target, g.amount);
            case EFFECT -> target.addPotionEffect(new PotionEffect(g.effect, PotionEffect.INFINITE_DURATION,
                    Math.max(0, g.amplifier - 1), true, false, true));
            case QUIRK -> {
                if (g.quirk == null) return;
                int newLevel = Math.max(plugin.quirks().levelOf(target, g.quirk), g.quirkLevel);
                plugin.quirks().assign(target, g.quirk, newLevel);
            }
        }
    }

    private void applyCost(Player target, Player demon, Clause cost) {
        switch (cost.type) {
            case RESOURCE -> {
                target.getInventory().removeItem(new ItemStack(cost.material, cost.amount));
                giveOrDrop(demon != null ? demon : target, new ItemStack(cost.material, cost.amount),
                        demon == null ? target.getLocation() : null);
            }
            case ATTRIBUTE -> applyAttribute(target, cost, false);
            case HEARTS -> removeHearts(target, cost.amount);
            case EFFECT -> target.addPotionEffect(new PotionEffect(cost.effect, PotionEffect.INFINITE_DURATION,
                    Math.max(0, cost.amplifier - 1), true, false, true));
            case QUIRK -> {
                if (cost.quirk == null) return;
                int lvl = Math.max(1, plugin.quirks().levelOf(target, cost.quirk));
                plugin.quirks().remove(target, cost.quirk);
                ItemStack shard = SoulShards.makeShard(cost.quirk, lvl);
                giveOrDrop(demon != null ? demon : target, shard, demon == null ? target.getLocation() : null);
            }
        }
    }

    private void giveOrDrop(Player preferred, ItemStack item) {
        giveOrDrop(preferred, item, null);
    }

    private void giveOrDrop(Player preferred, ItemStack item, Location fallback) {
        if (preferred != null && preferred.isOnline()) {
            preferred.getInventory().addItem(item).values()
                    .forEach(rest -> preferred.getWorld().dropItemNaturally(preferred.getLocation(), rest));
        } else if (fallback != null) {
            fallback.getWorld().dropItemNaturally(fallback, item);
        }
    }

    private void applyAttribute(Player player, Clause c, boolean positive) {
        double delta = c.attrKind.perTier * c.tier * (positive ? 1 : -1);
        NamespacedKey key = new NamespacedKey(plugin, "demon_attr_" + UUID.randomUUID());
        if (c.onItem) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand == null || hand.getType().isAir()) {
                applyAttributeToPlayer(player, c.attrKind.attribute, key, delta);
                return;
            }
            hand.editMeta(meta -> meta.addAttributeModifier(c.attrKind.attribute,
                    new AttributeModifier(key, delta, AttributeModifier.Operation.ADD_NUMBER,
                            EquipmentSlotGroup.MAINHAND)));
        } else {
            applyAttributeToPlayer(player, c.attrKind.attribute, key, delta);
        }
    }

    private void applyAttributeToPlayer(Player player, Attribute attribute, NamespacedKey key, double delta) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst != null) {
            inst.addModifier(new AttributeModifier(key, delta, AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private void addHearts(Player player, int hearts) {
        AttributeInstance hp = player.getAttribute(Attribute.MAX_HEALTH);
        if (hp == null) return;
        hp.setBaseValue(hp.getBaseValue() + hearts * 2.0);
        player.setHealth(Math.min(player.getHealth() + hearts * 2.0, hp.getValue()));
    }

    private void removeHearts(Player player, int hearts) {
        AttributeInstance hp = player.getAttribute(Attribute.MAX_HEALTH);
        if (hp == null) return;
        hp.setBaseValue(Math.max(2.0, hp.getBaseValue() - hearts * 2.0));
        player.setHealth(Math.min(player.getHealth(), hp.getValue()));
    }

    // ================= диспетчер кликов =================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (holder instanceof MenuHolder) {
            handleMenuClick(event, player);
        } else if (holder instanceof PickHolder) {
            handlePickClick(event, player);
        } else if (holder instanceof BuilderHolder bh) {
            handleBuilderClick(event, player, bh);
        } else if (holder instanceof ReviewHolder rh) {
            handleReviewClick(event, player, rh);
        }
    }

    // ---------- мелкие утилиты GUI ----------

    private static ItemStack button(Material material, String name, String... loreLines) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Msg.color(name));
            if (loreLines.length > 0) {
                List<Component> loreComp = new ArrayList<>();
                for (String line : loreLines) loreComp.add(Msg.color(line));
                meta.lore(loreComp);
            }
        });
        return item;
    }

    private static void lore(ItemStack item, String... lines) {
        item.editMeta(meta -> {
            List<Component> lore = new ArrayList<>();
            for (String line : lines) lore.add(Msg.color(line));
            meta.lore(lore);
        });
    }
}
