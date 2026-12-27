package me.darkz70.quirks.mob;

import me.darkz70.quirks.Keys;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Rabbit;
import org.bukkit.persistence.PersistentDataType;

/**
 * Зайцекрол — особый ушастик по заказу: рост как 1,5 кролика (царь — 1×).
 * Роль, точка дома и поколение хранятся в PDC кролика.
 */
public final class ZayceKrol {

    /** Роль зайцекрола. */
    public enum Role {
        FARMER("Фермер"), GUARD("Охранник"), ELITE("Элитный охранник"),
        RESIDENT("Житель"), TSAR("Царь"),
        DEPUTY("Депутат"), SERVANT("Слуга"), REVOLUTIONER("Революционер"),
        WORKER("Рабочий"), MINER("Шахтёр"), SCIENTIST("Учёный");

        public final String display;

        Role(String display) {
            this.display = display;
        }
    }

    private ZayceKrol() {}

    /**
     * Базовое поколение, с которого стартуют НОВЫЕ жители (роль RESIDENT) при
     * конвертации. Раньше было зашито как константа 60 — из-за этого свежеспавненные
     * жители навсегда показывали «поколение 60», даже когда у давно живущих жителей
     * оно давным-давно ушло далеко вперёд (растёт на 1 каждый час, см.
     * {@code ZayceKrolTask#hourlyGrowth}). Теперь значение настраиваемое: меняется
     * через меню «Команды зайцекролов» (кнопка «Поколение») или командой
     * {@code /quirk zayce gen <число>}, хранится в config.yml (zaycekrol.base-gen) и
     * само растёт на 1 каждый час вместе с жителями, чтобы новобранцы не выглядели
     * «из прошлого».
     */
    private static volatile int residentBaseGen = 60;

    public static int baseGen() {
        return residentBaseGen;
    }

    public static void setBaseGen(int gen) {
        residentBaseGen = gen;
    }

    public static boolean isZayce(Rabbit rabbit) {
        return rabbit.getPersistentDataContainer().has(Keys.zkRole, PersistentDataType.STRING);
    }

    public static Role roleOf(Rabbit rabbit) {
        String role = rabbit.getPersistentDataContainer().get(Keys.zkRole, PersistentDataType.STRING);
        if (role == null) return Role.RESIDENT;
        try {
            return Role.valueOf(role.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Role.RESIDENT;
        }
    }

    public static Location homeOf(Rabbit rabbit) {
        String raw = rabbit.getPersistentDataContainer().get(Keys.zkHome, PersistentDataType.STRING);
        if (raw == null) return rabbit.getLocation();
        try {
            String[] parts = raw.split(",");
            return new Location(rabbit.getWorld(),
                    Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
        } catch (RuntimeException ex) {
            return rabbit.getLocation();
        }
    }

    /**
     * Переносит «дом» моба (точку, куда он телепортируется/возвращается) в указанное
     * место. Используется, когда админ переставляет Царя/Учёного на поводке — после
     * отвязывания новое место ПОВОДКА становится новым домом (см. ZayceKrolListener).
     */
    public static void setHome(Rabbit rabbit, Location loc) {
        rabbit.getPersistentDataContainer().set(Keys.zkHome, PersistentDataType.STRING,
                loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ());
    }

    public static int genOf(Rabbit rabbit) {
        Integer gen = rabbit.getPersistentDataContainer().get(Keys.zkGen, PersistentDataType.INTEGER);
        return gen != null ? gen : residentBaseGen;
    }

    public static void genInc(Rabbit rabbit) {
        rabbit.getPersistentDataContainer().set(Keys.zkGen, PersistentDataType.INTEGER, genOf(rabbit) + 1);
    }

    /** Превращает кролика в зайцекрола с ролью (дом = текущая позиция). */
    public static void convert(Rabbit rabbit, Role role) {
        rabbit.getPersistentDataContainer().set(Keys.zkRole, PersistentDataType.STRING, role.name().toLowerCase());
        setHome(rabbit, rabbit.getLocation());
        if (role == Role.RESIDENT) {
            rabbit.getPersistentDataContainer().set(Keys.zkGen, PersistentDataType.INTEGER, residentBaseGen);
        }
        rabbit.customName(Msg.color("&eЗайцекрол &7· &f" + role.display));
        rabbit.setCustomNameVisible(true);
        rabbit.setRemoveWhenFarAway(false);
        // Учёный не двигается ВООБЩЕ — глушим ИИ целиком (не только патрулирование,
        // как у царя): никакого случайного блуждания, поворотов корпуса от испуга и т.п.
        // (тот же приём, что и «заморозка» мобов у причуды «Демон Азарта» — см. DemonAzartaSystem).
        rabbit.setAI(role != Role.SCIENTIST);
        // рост 1,5× (у царя — обычный кроличий)
        var scaleAttr = rabbit.getAttribute(Attribute.SCALE);
        if (scaleAttr != null) {
            scaleAttr.setBaseValue(role == Role.TSAR ? 1.0 : 1.5);
        }
        var healthAttr = rabbit.getAttribute(Attribute.MAX_HEALTH);
        if (healthAttr != null) {
            healthAttr.setBaseValue(switch (role) {
                case TSAR -> 32;              // у царя вдвое больше, чем у войск
                case ELITE -> 16;
                case GUARD -> 12;
                default -> 6;
            });
            rabbit.setHealth(healthAttr.getBaseValue());
        }
    }
}
