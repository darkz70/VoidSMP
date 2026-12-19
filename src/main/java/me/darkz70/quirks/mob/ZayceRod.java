package me.darkz70.quirks.mob;

import java.util.List;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

/**
 * «Удочка зайцекролов» — обычная удочка (визуально), которую выдаёт
 * {@code /quirk zayce ydochka <количество> <тип>}. При каждой поклёвке вместо рыбы рядом
 * с игроком появляется зайцекрол заданной роли; расходуется заданное количество раз,
 * потом исчезает. См. {@link me.darkz70.quirks.listener.ZayceRodListener}.
 */
public final class ZayceRod {

    private ZayceRod() {}

    public static ItemStack make(ZayceKrol.Role role, int count) {
        ItemStack item = new ItemStack(Material.FISHING_ROD);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&bУдочка зайцекролов &7(" + role.display + ")"));
            meta.lore(lore(role, count));
            meta.getPersistentDataContainer().set(Keys.zkRodRole, PersistentDataType.STRING, role.name());
            meta.getPersistentDataContainer().set(Keys.zkRodCount, PersistentDataType.INTEGER, count);
        });
        return item;
    }

    private static List<net.kyori.adventure.text.Component> lore(ZayceKrol.Role role, int count) {
        return List.of(
                Msg.color("&7Закинь в воду — вместо рыбы приплывёт зайцекрол."),
                Msg.color("&eТип: &f" + role.display),
                Msg.color("&eОсталось улова: &f" + count));
    }

    public static boolean isRod(@Nullable ItemStack item) {
        return item != null && item.getType() == Material.FISHING_ROD && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(Keys.zkRodRole, PersistentDataType.STRING);
    }

    @Nullable
    public static ZayceKrol.Role roleOf(ItemStack item) {
        if (!isRod(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(Keys.zkRodRole, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            return ZayceKrol.Role.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static int remaining(ItemStack item) {
        if (!isRod(item)) return 0;
        Integer n = item.getItemMeta().getPersistentDataContainer().get(Keys.zkRodCount, PersistentDataType.INTEGER);
        return n == null ? 0 : n;
    }

    /** Уменьшает счётчик улова на 1, обновляет лор предмета. Возвращает новое значение. */
    public static int decrement(ItemStack item) {
        int left = Math.max(0, remaining(item) - 1);
        ZayceKrol.Role role = roleOf(item);
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(Keys.zkRodCount, PersistentDataType.INTEGER, left);
            if (role != null) meta.lore(lore(role, left));
        });
        return left;
    }
}
