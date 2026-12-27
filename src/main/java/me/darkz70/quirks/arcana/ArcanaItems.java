package me.darkz70.quirks.arcana;

import java.util.List;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

/**
 * Предметы НОВОЙ системы магии Arcana: Кристалл фокуса (см. {@link
 * me.darkz70.quirks.mechanic.BrewTree#makeFocusCrystal()}), наложенный на ЛЮБОЙ
 * предмет (см. {@link me.darkz70.quirks.mechanic.BrewTree#focusFusion}), и 12
 * фолиантов стихий. Причуда НЕ требуется — это полностью открытая для любого
 * игрока система (в отличие от старой 6-стихийной магии, которая теперь снова
 * требует причуду «Маг» и кастуется Посохом Стихий — см. {@link
 * me.darkz70.quirks.mechanic.BrewTree#makeElementStaff()}).
 */
public final class ArcanaItems {

    private ArcanaItems() {}

    /** Предмет с наложенным Кристаллом фокуса (любой предмет — см. BrewTree.focusFusion). */
    public static boolean isFocusStaff(@Nullable ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(Keys.arcanaFocus, PersistentDataType.BYTE);
    }

    /** Фолиант стихии: ПКМ изучает стихию (1 ур.) — причуда НЕ нужна, доступно любому игроку. */
    public static ItemStack makeTome(Arcana element) {
        ItemStack item = new ItemStack(Material.BOOK);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&5&l" + element.emoji() + " Фолиант: " + element.display()));
            meta.lore(List.of(
                    Msg.color("&7&oДревние письмена об Аркане стихии " + element.display().toLowerCase()),
                    Msg.color("&8—————————————"),
                    Msg.color("&eПКМ: &7изучить стихию — &aпричуда НЕ нужна"),
                    Msg.color("&7Кастуется любым предметом с Кристаллом фокуса."),
                    Msg.color("&8Вторую и дальнейшие стихии можно изучить"),
                    Msg.color("&8только имея хотя бы одну 20-го уровня."),
                    Msg.color("&8VoidSMP"))
            );
            meta.getPersistentDataContainer().set(Keys.arcanaFreeBook, PersistentDataType.STRING, element.id());
        });
        return item;
    }

    @Nullable
    public static Arcana tomeElement(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(Keys.arcanaFreeBook, PersistentDataType.STRING);
        return Arcana.byId(id);
    }
}
