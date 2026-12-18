package me.darkz70.quirks.mechanic;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Лупа / Супер лупа — по заказу Лёши: тычешь ПКМ по блоку (не ломая его) и
 * узнаёшь последние взаимодействия с ним — сломал/поставил/забрал (если это
 * хранилище), с точным временем до минуты. Если взаимодействие совершил
 * игрок, у которого на тот момент был OP — имя скрывается («Игрок #####»),
 * чтобы не светить действия админов при модерации/расследованиях.
 *
 * <p>Лупа (аметист + подзорная труба + кисточка) помнит последние 5
 * взаимодействий с блоком. Супер лупа (+ незеритовый слиток, отдельный крафт
 * с нуля) — последние 15. Оба рецепта скрыты в книге рецептов, пока игрок не
 * скрафтит обычную лупу хотя бы раз (см. {@link me.darkz70.quirks.listener.CraftListener#onCraft}).</p>
 *
 * <p>Журнал — ТОЛЬКО в оперативной памяти (не переживает рестарт сервера, как
 * CoreProtect не дублируем), с жёстким лимитом по числу отслеживаемых блоков
 * (вытесняются самые давно тронутые), чтобы не раздувать память на долгоиграющем
 * сервере. На каждый блок хранится не больше 15 последних записей — этого
 * достаточно и обычной, и супер лупе.</p>
 */
public final class LoupeSystem implements Listener {

    private static final int MAX_RECORDS_PER_BLOCK = 15;
    private static final int MAX_TRACKED_BLOCKS = 50_000;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private enum Kind { BROKEN, PLACED, TOOK }

    private record BlockKey(UUID world, int x, int y, int z) {
        static BlockKey of(Location loc) {
            return new BlockKey(loc.getWorld().getUID(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        }
    }

    private record Interaction(UUID actor, long epochMillis, Kind kind, Material material, int amount, boolean wasOp) {}

    /** Хранилища, в которых отслеживаем «забрал» (клик по верхнему инвентарю с изъятием предмета). */
    private static final Set<InventoryType> STORAGE_TYPES = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.DISPENSER, InventoryType.DROPPER, InventoryType.HOPPER,
            InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER,
            InventoryType.BREWING);

    private static final Set<InventoryAction> TAKE_ACTIONS = EnumSet.of(
            InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_HALF, InventoryAction.PICKUP_SOME,
            InventoryAction.PICKUP_ONE, InventoryAction.MOVE_TO_OTHER_INVENTORY,
            InventoryAction.HOTBAR_SWAP, InventoryAction.HOTBAR_MOVE_AND_READD,
            InventoryAction.COLLECT_TO_CURSOR);

    // LRU по числу БЛОКОВ (не записей): самый давно нетронутый блок вытесняется первым.
    private final Map<BlockKey, Deque<Interaction>> log = new LinkedHashMap<>(1024, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BlockKey, Deque<Interaction>> eldest) {
            return size() > MAX_TRACKED_BLOCKS;
        }
    };

    private final VoidQuirksPlugin plugin;

    public LoupeSystem(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // ---------- предмет ----------

    public static int tierOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer tier = item.getItemMeta().getPersistentDataContainer().get(Keys.loupeTier, PersistentDataType.INTEGER);
        return tier == null ? 0 : tier;
    }

    public static boolean isLoupe(ItemStack item) {
        return tierOf(item) >= 1;
    }

    public static boolean isSuperLoupe(ItemStack item) {
        return tierOf(item) == 2;
    }

    private static int capacityFor(int tier) {
        return tier == 2 ? 15 : 5;
    }

    public static ItemStack makeLoupe() {
        ItemStack item = new ItemStack(Material.SPYGLASS);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&b&lЛупа"));
            meta.lore(List.of(
                    Msg.color("&7ПКМ по блоку — узнать последние &f5"),
                    Msg.color("&7взаимодействий с ним (сломал/поставил/"),
                    Msg.color("&7забрал — для хранилищ), с точным временем."),
                    Msg.color("&8Действия ОП-игроков на момент действия скрыты.")));
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("void_loupe"));
            meta.setCustomModelDataComponent(cmd);
            meta.getPersistentDataContainer().set(Keys.loupeTier, PersistentDataType.INTEGER, 1);
        });
        return item;
    }

    public static ItemStack makeSuperLoupe() {
        ItemStack item = new ItemStack(Material.SPYGLASS);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&5&lСупер лупа"));
            meta.lore(List.of(
                    Msg.color("&7ПКМ по блоку — узнать последние &f15"),
                    Msg.color("&7взаимодействий с ним (сломал/поставил/"),
                    Msg.color("&7забрал — для хранилищ), с точным временем."),
                    Msg.color("&8Действия ОП-игроков на момент действия скрыты.")));
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("void_super_loupe"));
            meta.setCustomModelDataComponent(cmd);
            meta.getPersistentDataContainer().set(Keys.loupeTier, PersistentDataType.INTEGER, 2);
        });
        return item;
    }

    // ---------- запись в журнал ----------

    private void record(Location loc, Player actor, Kind kind, Material material, int amount) {
        if (loc.getWorld() == null) return;
        BlockKey key = BlockKey.of(loc);
        Deque<Interaction> deque = log.computeIfAbsent(key, k -> new ArrayDeque<>(MAX_RECORDS_PER_BLOCK));
        deque.addLast(new Interaction(actor.getUniqueId(), System.currentTimeMillis(), kind, material, amount,
                actor.isOp()));
        while (deque.size() > MAX_RECORDS_PER_BLOCK) {
            deque.pollFirst();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        record(event.getBlock().getLocation(), event.getPlayer(), Kind.BROKEN, event.getBlock().getType(), 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        record(placed.getLocation(), event.getPlayer(), Kind.PLACED, placed.getType(), 1);
    }

    /**
     * «Забрал» — только изъятие предмета ИЗ хранилища (клик по верхнему
     * инвентарю контейнера), не наоборот: по заявке Лёши складывание предметов
     * В хранилище не логируется, только их пропажа оттуда. Количество для
     * частичных кликов (половина стака/один предмет) — приближённое, это
     * инструмент для быстрой проверки, а не полноценный аудит-лог.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onContainerTake(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!STORAGE_TYPES.contains(top.getType())) return;
        if (event.getClickedInventory() != top) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!TAKE_ACTIONS.contains(event.getAction())) return;
        ItemStack taken = event.getCurrentItem();
        if (taken == null || taken.getType().isAir()) return;
        Location loc = top.getLocation();
        if (loc == null) return;

        int amount = switch (event.getAction()) {
            case PICKUP_ONE -> 1;
            case PICKUP_HALF -> (taken.getAmount() + 1) / 2;
            default -> taken.getAmount();
        };
        record(loc, player, Kind.TOOK, taken.getType(), amount);
    }

    // ---------- использование (ПКМ по блоку) ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        int tier = tierOf(event.getItem());
        if (tier == 0) return;
        // лупа только показывает историю — не открывает сундуки/двери/люки и т.п.
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        showHistory(event.getPlayer(), clicked.getLocation(), tier);
    }

    private void showHistory(Player viewer, Location loc, int tier) {
        int limit = capacityFor(tier);
        Deque<Interaction> deque = log.get(BlockKey.of(loc));
        if (deque == null || deque.isEmpty()) {
            viewer.sendMessage(Msg.color("&7[Лупа] История взаимодействий с этим блоком пуста."));
            return;
        }
        List<Interaction> list = new ArrayList<>(deque); // от старых к новым
        Collections.reverse(list);                        // теперь от новых к старым
        int shown = Math.min(limit, list.size());

        viewer.sendMessage(Msg.color("&b&l✦ Лупа &7— последние &f" + shown + "&7 взаимодействи"
                + endingFor(shown) + " с блоком:"));
        for (int i = 0; i < shown; i++) {
            Interaction it = list.get(i);
            Component who = it.wasOp()
                    ? Msg.color("&8Игрок &7#####")
                    : Msg.color("&f" + nameOf(it.actor()));
            Component verb = switch (it.kind()) {
                case BROKEN -> Msg.color("&cсломал");
                case PLACED -> Msg.color("&aпоставил");
                case TOOK -> Msg.color("&eзабрал");
            };
            String time = TIME_FORMAT.format(Instant.ofEpochMilli(it.epochMillis()).atZone(ZoneId.systemDefault()));
            Component line = Msg.color("&7" + (i + 1) + ". ")
                    .append(who).append(Msg.color(" &7"))
                    .append(verb).append(Msg.color(" "))
                    .append(Component.translatable(new ItemStack(it.material())));
            if (it.kind() == Kind.TOOK && it.amount() > 1) {
                line = line.append(Msg.color(" &7×" + it.amount()));
            }
            line = line.append(Msg.color(" &8(" + time + ")"));
            viewer.sendMessage(line);
        }
    }

    /** Склонение «взаимодействи[е/я/й]» по числу n (русская грамматика). */
    private static String endingFor(int n) {
        int mod100 = n % 100;
        int mod10 = n % 10;
        if (mod100 >= 11 && mod100 <= 14) return "й";
        if (mod10 == 1) return "е";
        if (mod10 >= 2 && mod10 <= 4) return "я";
        return "й";
    }

    private static String nameOf(UUID uuid) {
        String name = Bukkit.getOfflinePlayer(uuid).getName();
        return name == null ? "Неизвестный" : name;
    }
}
