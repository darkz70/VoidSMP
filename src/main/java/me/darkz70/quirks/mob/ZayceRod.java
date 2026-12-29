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
 * {@code /quirk zayce ydochka <количество> <тип>}. Одноразовая: правый клик (не обязательно
 * в воде) сразу призывает в области 3x3 блока вокруг игрока заданное количество (до 100)
 * зайцекролов заданной роли, после чего удочка ломается. См.
 * {@link me.darkz70.quirks.listener.ZayceRodListener}.
 */
public final class ZayceRod {

    private ZayceRod() {}

    public static ItemStack make(ZayceKrol.Role role, int count) {
        ItemStack item = new ItemStack(Material.FISHING_ROD);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&bУдочка зайцекролов &7(" + role.display + ")"));
            meta.lore(List.of(
                    Msg.color("&7Правый клик — призовёт зайцекролов в области 3x3 рядом с тобой и сломается."),
                    Msg.color("&eТип: &f" + role.display),
                    Msg.color("&eКоличество: &f" + count),
                    Msg.color("&8Одноразовая.")));
            meta.getPersistentDataContainer().set(Keys.zkRodRole, PersistentDataType.STRING, role.name());
            meta.getPersistentDataContainer().set(Keys.zkRodCount, PersistentDataType.INTEGER, count);
        });
        return item;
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

    public static int countOf(ItemStack item) {
        if (!isRod(item)) return 0;
        Integer n = item.getItemMeta().getPersistentDataContainer().get(Keys.zkRodCount, PersistentDataType.INTEGER);
        return n == null ? 0 : n;
    }
}
