package me.darkz70.quirks.mob;

import java.util.Locale;
import me.darkz70.quirks.Keys;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.PiglinBrute;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

/**
 * «Чертики» — адские мобы (по заявке Лёши), вызываются только админ-командой
 * {@code /quirk imp spawn <fast|big|thrower> [кол-во]}, без естественного спавна и без
 * полоски боссбара — просто очень крепкие враги. База — {@link PiglinBrute} (враждебен
 * всегда, не боится золота, не превращается обратно в зомби-свинолюда): визуально
 * ближе всего к «адскому воину» без необходимости рисовать новую 3D-модель.
 *
 * <p>Все три вида дерутся «адскими вилами» — обычным {@link Material#TRIDENT}
 * (без новой текстуры/модели, см. решение по задаче) — и наносят фиксированно 11 урона,
 * поджигают и отбрасывают жертву при каждом попадании (и в ближнем бою, и брошенными
 * вилами у METATEL), см. {@link me.darkz70.quirks.task.HellImpManager}.</p>
 */
public final class HellImp {

    private HellImp() {}

    /** Половина ХП Варден (500 -&gt; 250) — общая для всех трёх видов чертиков. */
    public static final double MAX_HEALTH = 250.0;

    /** Фиксированный урон «адских вил» — и в ближнем бою, и брошенными. */
    public static final double PITCHFORK_DAMAGE = 11.0;

    /** Сколько тиков горит жертва после удара вилами (5 сек). */
    public static final int IGNITE_TICKS = 100;

    /** Сила отбрасывания при ударе вилами. */
    public static final double KNOCKBACK_POWER = 1.35;

    public enum Kind {
        /** Быстрый чертик — высокая скорость передвижения, бьёт только вилами в ближнем бою. */
        FAST("Быстрый чертик", 1.4, false),
        /** Большой чертик — увеличенный масштаб (больше хитбокс => достаёт вилами дальше). */
        BIG("Большой чертик", 1.0, false),
        /** Чертик-метатель — кидает вилы как трезубец с Верностью, они возвращаются к нему. */
        THROWER("Чертик-метатель", 1.0, true);

        public final String display;
        public final double speedMultiplier;
        public final boolean throwsPitchfork;

        Kind(String display, double speedMultiplier, boolean throwsPitchfork) {
            this.display = display;
            this.speedMultiplier = speedMultiplier;
            this.throwsPitchfork = throwsPitchfork;
        }

        public static @Nullable Kind byId(String raw) {
            if (raw == null) return null;
            try {
                return Kind.valueOf(raw.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
    }

    /** «Адские вилы» — обычный трезубец (визуал без новой модели), с Верностью у метателя. */
    public static ItemStack pitchfork(boolean loyalty) {
        ItemStack item = new ItemStack(Material.TRIDENT);
        item.editMeta(meta -> {
            meta.displayName(me.darkz70.quirks.util.Msg.color("&c&lАдские вилы"));
            meta.setUnbreakable(true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES, org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE);
            if (loyalty) {
                meta.addEnchant(org.bukkit.enchantments.Enchantment.LOYALTY, 3, true);
            }
        });
        return item;
    }

    public static boolean isImp(@Nullable Entity entity) {
        return entity != null && entity instanceof PiglinBrute
                && entity.getPersistentDataContainer().has(Keys.hellImpKind, PersistentDataType.STRING);
    }

    public static @Nullable Kind kindOf(@Nullable Entity entity) {
        if (!isImp(entity)) return null;
        String raw = entity.getPersistentDataContainer().get(Keys.hellImpKind, PersistentDataType.STRING);
        return Kind.byId(raw);
    }

    /** Создаёт чертика заданного вида в точке; сам выставляет атрибуты/экипировку/метку. */
    public static PiglinBrute spawn(Location at, Kind kind) {
        PiglinBrute imp = at.getWorld().spawn(at, PiglinBrute.class);
        imp.setPersistent(true);
        imp.setRemoveWhenFarAway(false);
        imp.setCanPickupItems(false);
        // чертики могут появляться где угодно (не только в Нижнем мире) — без этого они
        // сами собой превратились бы в зомби-свинолюдов через ~15 сек вне Нижнего мира
        imp.setImmuneToZombification(true);
        imp.customName(me.darkz70.quirks.util.Msg.color("&4" + kind.display));
        imp.setCustomNameVisible(true);
        imp.getPersistentDataContainer().set(Keys.hellImpKind, PersistentDataType.STRING, kind.name());
        imp.getPersistentDataContainer().set(Keys.noLoot, PersistentDataType.BYTE, (byte) 1);

        AttributeInstance hp = imp.getAttribute(Attribute.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(MAX_HEALTH);
        imp.setHealth(MAX_HEALTH);

        AttributeInstance speed = imp.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * kind.speedMultiplier);

        if (kind == Kind.BIG) {
            AttributeInstance scale = imp.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(scale.getBaseValue() * 1.6);
            AttributeInstance follow = imp.getAttribute(Attribute.FOLLOW_RANGE);
            if (follow != null) follow.setBaseValue(Math.max(follow.getBaseValue(), 42.0));
        }

        EntityEquipment eq = imp.getEquipment();
        if (eq != null) {
            eq.setItemInMainHand(pitchfork(kind.throwsPitchfork));
            eq.setItemInMainHandDropChance(0f);
            eq.setHelmetDropChance(0f);
            eq.setChestplateDropChance(0f);
            eq.setLeggingsDropChance(0f);
            eq.setBootsDropChance(0f);
        }
        return imp;
    }
}
