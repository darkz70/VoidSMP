package me.darkz70.quirks.mechanic;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.jetbrains.annotations.Nullable;

/**
 * Косметический трейл частиц за игроком — косметическая НАГРАДА, которую админ
 * выдаёт ОДНОМУ конкретному игроку через /gaid → Эффекты → «✦ Трейлы» (выбор
 * игрока из онлайна, затем выбор трейла для него), не самовыбор и не
 * глобальный переключатель «все / только админы». Частота и количество частиц
 * (но не аудитория) настраиваются через /gaid → Эффекты → Переключатели, см.
 * {@code particle-trails.*} в config.yml и {@link
 * me.darkz70.quirks.task.ParticleTrailTask}. Выбор хранится в {@code
 * PlayerData#particleTrail()} (id этого enum в нижнем регистре).
 *
 * <p>#8 бэклога: минимум 30 трейлов на выбор (было 12) — набор расширен молнией/
 * энергией (#3: {@link Particle#ELECTRIC_SPARK}) и ещё ~20 разными тематическими
 * трейлами, чтобы дать реальный выбор.</p>
 */
public enum ParticleTrail {

    FLAME("Пламя", Material.BLAZE_POWDER, Particle.FLAME, null, 0f),
    SOUL("Душа", Material.SOUL_LANTERN, Particle.SOUL, null, 0f),
    HEART("Сердца", Material.POPPY, Particle.HEART, null, 0f),
    WATER("Вода", Material.WATER_BUCKET, Particle.DRIPPING_WATER, null, 0f),
    SNOW("Снег", Material.SNOWBALL, Particle.SNOWFLAKE, null, 0f),
    END("Края", Material.ENDER_PEARL, Particle.PORTAL, null, 0f),
    GLOW("Свечение", Material.GLOW_INK_SAC, Particle.GLOW, null, 0f),
    WITCH("Ведьма", Material.CAULDRON, Particle.WITCH, null, 0f),
    CRIT("Крит", Material.IRON_SWORD, Particle.CRIT, null, 0f),
    GOLD("Золото", Material.GOLD_NUGGET, Particle.DUST, Color.fromRGB(255, 200, 40), 1.4f),
    PINK("Розовый", Material.PINK_DYE, Particle.DUST, Color.fromRGB(255, 120, 180), 1.4f),
    VOID("Пустота", Material.ENDER_EYE, Particle.DUST, Color.fromRGB(90, 20, 120), 1.6f),
    // ---------- #3: молния и энергия ----------
    LIGHTNING("Молния", Material.LIGHTNING_ROD, Particle.ELECTRIC_SPARK, null, 0f),
    ENERGY("Энергия", Material.AMETHYST_SHARD, Particle.ELECTRIC_SPARK, null, 0f),
    // ---------- #8: расширение набора до 30+ трейлов ----------
    LAVA("Лава", Material.LAVA_BUCKET, Particle.LAVA, null, 0f),
    ASH("Пепел", Material.GUNPOWDER, Particle.ASH, null, 0f),
    SMOKE("Дым", Material.CAMPFIRE, Particle.SMOKE, null, 0f),
    CLOUD("Облако", Material.WHITE_WOOL, Particle.CLOUD, null, 0f),
    SCULK("Скалк", Material.SCULK, Particle.SCULK_SOUL, null, 0f),
    SCULK_CHARGE("Заряд скалка", Material.SCULK_SENSOR, Particle.SCULK_CHARGE_POP, null, 0f),
    SPLASH("Всплеск", Material.TROPICAL_FISH, Particle.SPLASH, null, 0f),
    DOLPHIN("Дельфин", Material.HEART_OF_THE_SEA, Particle.DOLPHIN, null, 0f),
    DRIPSTONE("Капля", Material.POINTED_DRIPSTONE, Particle.DRIPPING_DRIPSTONE_WATER, null, 0f),
    FIREWORK("Салют", Material.FIREWORK_ROCKET, Particle.FIREWORK, null, 0f),
    TOTEM("Тотем", Material.TOTEM_OF_UNDYING, Particle.TOTEM_OF_UNDYING, null, 0f),
    ANGRY("Злость", Material.COBWEB, Particle.ANGRY_VILLAGER, null, 0f),
    HAPPY("Радость", Material.EMERALD, Particle.HAPPY_VILLAGER, null, 0f),
    DRAGON("Дракон", Material.DRAGON_BREATH, Particle.DRAGON_BREATH, null, 0f),
    MYCELIUM("Мицелий", Material.MYCELIUM, Particle.MYCELIUM, null, 0f),
    COMPOST("Природа", Material.BONE_MEAL, Particle.COMPOSTER, null, 0f),
    SQUID_INK("Чернила", Material.INK_SAC, Particle.SQUID_INK, null, 0f),
    SWEEP("Клинок", Material.IRON_SWORD, Particle.SWEEP_ATTACK, null, 0f),
    RED("Красный", Material.RED_DYE, Particle.DUST, Color.fromRGB(230, 40, 40), 1.4f),
    CYAN("Бирюзовый", Material.CYAN_DYE, Particle.DUST, Color.fromRGB(30, 220, 210), 1.4f),
    LIME("Лайм", Material.LIME_DYE, Particle.DUST, Color.fromRGB(140, 230, 50), 1.4f),
    ICE_BLUE("Ледяной", Material.BLUE_ICE, Particle.DUST, Color.fromRGB(150, 210, 255), 1.6f);

    private final String display;
    private final Material icon;
    private final Particle particle;
    @Nullable
    private final Color color;
    private final float dustSize;

    ParticleTrail(String display, Material icon, Particle particle, @Nullable Color color, float dustSize) {
        this.display = display;
        this.icon = icon;
        this.particle = particle;
        this.color = color;
        this.dustSize = dustSize;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public String display() {
        return display;
    }

    public Material icon() {
        return icon;
    }

    public Particle particle() {
        return particle;
    }

    @Nullable
    public Color color() {
        return color;
    }

    public float dustSize() {
        return dustSize;
    }

    @Nullable
    public static ParticleTrail byId(@Nullable String id) {
        if (id == null) return null;
        for (ParticleTrail t : values()) {
            if (t.id().equalsIgnoreCase(id)) return t;
        }
        return null;
    }
}
