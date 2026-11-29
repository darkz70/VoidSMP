package me.darkz70.quirks.mechanic;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.jetbrains.annotations.Nullable;

/**
 * Косметический трейл частиц за игроком — доступен ЛЮБОМУ игроку (не причуда и не
 * магия, чисто визуал), выбирается через /gaid → «Трейлы частиц» (см. {@link
 * me.darkz70.quirks.command.GaidFx#openTrails}). Выбор хранится в {@code
 * PlayerData#particleTrail()} (id этого enum в нижнем регистре) и применяется каждые
 * 6 тиков в {@link me.darkz70.quirks.task.ParticleTrailTask}.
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
    VOID("Пустота", Material.ENDER_EYE, Particle.DUST, Color.fromRGB(90, 20, 120), 1.6f);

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
