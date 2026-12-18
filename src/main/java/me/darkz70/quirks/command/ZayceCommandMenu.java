package me.darkz70.quirks.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.ZayceKrol;
import me.darkz70.quirks.util.Msg;
import me.darkz70.quirks.util.Perms;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * Shift+ЛКМ (удар) по ЛЮБОМУ зайцекролу (OP/quirks.admin) — меню КОМАНД:
 * назначить конкретного игрока (или нескольких) целью атаки — ОТДЕЛЬНО для
 * революционеров и отдельно для царских войск (охрана + элита). Команда
 * действует на ВСЮ фракцию сразу (не только на моба, по которому ударили), в
 * том числе на ещё не заспавненных бойцов, и остаётся в силе, пока её не
 * сбросят. Удар гасится (моб не получает урон) — это просто способ прицелиться.
 * <p>
 * Раньше это меню открывалось Shift+ПКМ, но этот слот теперь занят механикой
 * вселения ({@link me.darkz70.quirks.listener.XyzPossessionListener}) — по
 * заявке Лёши Shift+ПКМ на зайцекроле должен вселять админа в моба, как и у
 * остальных поддерживаемых видов, а не открывать меню приказов.
 * <p>
 * Кнопка «Управлять» в этом же меню открывает {@link ZayceMobMenu} — имя и
 * партию одного конкретного моба.
 */
public final class ZayceCommandMenu implements Listener {

    private final VoidQuirksPlugin plugin;
    private final Set<UUID> genPending = new java.util.HashSet<>(); // админы, ожидающие ввода числа в чате

    /** mob — конкретный зайцекрол, по которому кликнули (нужен для кнопки «Управлять»). */
    private record Holder(String page, UUID mob) implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 54, Component.empty());
        }
    }

    public ZayceCommandMenu(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /** Приоритет LOW — чтобы погасить урон ДО {@code ZayceKrolListener#onTsarHit} (ignoreCancelled=true). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = false)
    public void onAttack(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Rabbit rabbit)) return;
        if (!ZayceKrol.isZayce(rabbit)) return;
        if (!(event.getDamager() instanceof Player admin)) return;
        if (!Perms.isAdmin(admin)) return;
        if (!admin.isSneaking()) return;
        event.setCancelled(true);
        openRoot(admin, rabbit.getUniqueId());
    }

    /** #6: добавлена кнопка «Управлять» — открывает меню имени/партии (ZayceMobMenu)
     *  того конкретного зайцекрола, по которому ударили. */
    private void openRoot(Player admin, UUID mobId) {
        Inventory inv = Bukkit.createInventory(new Holder("root", mobId), 27,
                Msg.color("&eКоманды зайцекролов"));
        inv.setItem(11, btn(Material.ZOMBIE_HEAD, "&cРеволюционеры",
                "&7Назначить цель(и) атаки для революционеров",
                targetsLine(plugin.zayceTask().revolutionerTargets())));
        inv.setItem(13, btn(Material.WRITABLE_BOOK, "&aУправлять",
                "&7Поменять имя/партию ЭТОГО зайцекрола"));
        inv.setItem(15, btn(Material.GOLDEN_HELMET, "&bЦарские войска",
                "&7Назначить цель(и) атаки для охраны и элиты",
                targetsLine(plugin.zayceTask().loyalistTargets())));
        inv.setItem(17, btn(Material.EXPERIENCE_BOTTLE, "&dПоколение жителей",
                "&7Сейчас: &f" + ZayceKrol.baseGen(),
                "&7С этого поколения стартуют НОВЫЕ жители",
                "&7(растёт на 1 каждый час вместе со всеми).",
                "&eКлик — ввести новое число в чате"));
        inv.setItem(22, btn(Material.ARROW, "&7Закрыть"));
        admin.openInventory(inv);
    }

    private String targetsLine(Set<UUID> targets) {
        if (targets.isEmpty()) return "&8Сейчас целей нет";
        StringBuilder names = new StringBuilder();
        for (UUID id : targets) {
            Player p = Bukkit.getPlayer(id);
            if (names.length() > 0) names.append(", ");
            names.append(p != null ? p.getName() : "офлайн");
        }
        return "&8Цели: &f" + names;
    }

    private void openFaction(Player admin, String faction, UUID mobId) {
        Set<UUID> targets = targetsOf(faction);
        Inventory inv = Bukkit.createInventory(new Holder("faction:" + faction, mobId), 54,
                Msg.color(faction.equals("rev") ? "&cЦели революционеров" : "&bЦели царских войск"));
        int slot = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (slot >= 52) break;
            boolean picked = targets.contains(online.getUniqueId());
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(SkullMeta.class, meta -> {
                meta.setOwningPlayer(online);
                meta.displayName(Msg.color((picked ? "&a✔ " : "&7") + online.getName()));
                List<Component> lore = new ArrayList<>();
                lore.add(Msg.color(picked ? "&aВ списке целей — клик, чтобы убрать"
                        : "&7Клик — добавить в цели"));
                meta.lore(lore);
            });
            inv.setItem(slot++, head);
        }
        inv.setItem(52, btn(Material.BARRIER, "&cОчистить все цели"));
        inv.setItem(53, btn(Material.ARROW, "&7Назад"));
        admin.openInventory(inv);
    }

    private Set<UUID> targetsOf(String faction) {
        return faction.equals("rev") ? plugin.zayceTask().revolutionerTargets()
                : plugin.zayceTask().loyalistTargets();
    }

    @EventHandler(ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player admin)) return;

        if (holder.page().equals("root")) {
            switch (event.getRawSlot()) {
                case 11 -> openFaction(admin, "rev", holder.mob());
                case 13 -> { // #6: «Управлять» — меню имени/партии этого конкретного зайцекрола
                    admin.closeInventory();
                    var entity = admin.getWorld().getEntity(holder.mob());
                    if (entity instanceof Rabbit rabbit) {
                        Bukkit.getScheduler().runTask(plugin, () -> plugin.zayceMobMenu().openRoot(admin, rabbit));
                    } else {
                        admin.sendMessage(Msg.color("&cЗайцекрол больше не существует."));
                    }
                }
                case 15 -> openFaction(admin, "loy", holder.mob());
                case 17 -> {
                    genPending.add(admin.getUniqueId());
                    admin.closeInventory();
                    admin.sendMessage(Msg.color("&dВведи в чате число — новое поколение для будущих жителей"
                            + " (сейчас: &f" + ZayceKrol.baseGen() + "&d):"));
                }
                case 22 -> admin.closeInventory();
                default -> { }
            }
            return;
        }

        if (!holder.page().startsWith("faction:")) return;
        String faction = holder.page().substring("faction:".length());
        Set<UUID> targets = targetsOf(faction);
        int slot = event.getRawSlot();
        if (slot == 53) {
            openRoot(admin, holder.mob());
            return;
        }
        if (slot == 52) {
            targets.clear();
            admin.sendMessage(Msg.color("&aЦели очищены."));
            openFaction(admin, faction, holder.mob());
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;
        if (!(clicked.getItemMeta() instanceof SkullMeta skull) || skull.getOwnerProfile() == null) return;
        UUID targetId = skull.getOwnerProfile().getUniqueId();
        boolean added = targets.add(targetId);
        if (!added) targets.remove(targetId);
        Player target = Bukkit.getPlayer(targetId);
        String name = target != null ? target.getName() : targetId.toString();
        admin.sendMessage(Msg.color(added
                ? "&a" + name + " добавлен(а) в цели."
                : "&7" + name + " убран(а) из целей."));
        openFaction(admin, faction, holder.mob());
    }

    @EventHandler
    public void onGenChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        Player admin = event.getPlayer();
        if (!genPending.remove(admin.getUniqueId())) return;
        event.setCancelled(true);
        String text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                int gen = Integer.parseInt(text);
                ZayceKrol.setBaseGen(gen);
                plugin.getConfig().set("zaycekrol.base-gen", gen);
                plugin.saveConfig();
                admin.sendMessage(Msg.color("&aПоколение новых жителей установлено: &f" + gen));
            } catch (NumberFormatException ex) {
                admin.sendMessage(Msg.color("&cНужно просто число, например: 500. Попробуй ещё раз через меню."));
            }
        });
    }

    private ItemStack btn(Material mat, String name, String... lore) {
        List<Component> lines = new ArrayList<>();
        for (String l : lore) lines.add(Msg.color(l));
        ItemStack stack = new ItemStack(mat);
        stack.editMeta(meta -> {
            meta.displayName(Msg.color(name));
            meta.lore(lines);
        });
        return stack;
    }
}
