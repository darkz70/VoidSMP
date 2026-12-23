package me.darkz70.quirks.boss;

import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.entity.EntityType;

/**
 * 9 демонов-грехов — боссы VoidSMP. Порядок (tier 1..9) задаёт примерную силу и
 * порядок прохождения: Люцифер (8) и Морте (9) — финал. Люцифер подаёт себя как
 * сильнейшего и формально идёт предпоследним; на деле САМЫЙ сильный — Морте
 * (9-й, финальный босс) — он просто делал вид, что признаёт главенство Люцифера.
 * Поэтому у Морте статы выше, чем у Люцифера, несмотря на лор о «мнимом» подчинении.
 */
public enum BossKind {

    ASHER("asher", "Ашер", "Демон Страсти", 1,
            120.0, 7.0, 1.0, Color.fromRGB(0xFF5DA2), Particle.HEART),
    ANOMIA("anomia", "Аномия", "Демон Безнравственности", 2,
            160.0, 8.0, 1.05, Color.fromRGB(0x9B30FF), Particle.WITCH),
    GULLA("gulla", "Гулла", "Демон Чревоугодия", 3,
            220.0, 9.0, 0.95, Color.fromRGB(0xA05A2C), Particle.CRIMSON_SPORE),
    RAGIEL("ragiel", "Рагиэль", "Демон Гнева", 4,
            260.0, 11.0, 1.15, Color.fromRGB(0xFF2E2E), Particle.FLAME),
    MAMON("mamon", "Мамон", "Демон Алчности", 5,
            300.0, 11.0, 1.0, Color.fromRGB(0xD4AF37), Particle.HAPPY_VILLAGER),
    ERIS("eris", "Эрис", "Демон Раздора", 6,
            340.0, 12.0, 1.1, Color.fromRGB(0xD946EF), Particle.PORTAL),
    STAGNIS("stagnis", "Стагнис", "Демон Деградации", 7,
            380.0, 12.0, 0.9, Color.fromRGB(0x4B5320), Particle.SQUID_INK),
    LUCIFER("lucifer", "Люцифер", "Демон Гордыни", 8,
            460.0, 15.0, 1.1, Color.fromRGB(0xFFD700), Particle.FLAME),
    MORTE("morte", "Морте", "Демон Смерти", 9,
            560.0, 17.0, 1.2, Color.fromRGB(0x2B2B2B), Particle.SOUL);

    public final String id;
    public final String shortName;
    public final String title;
    public final int tier;
    public final double maxHealth;
    public final double attackDamage;
    public final double speedMultiplier;
    public final Color auraColor;
    public final Particle theme;

    BossKind(String id, String shortName, String title, int tier, double maxHealth, double attackDamage,
             double speedMultiplier, Color auraColor, Particle theme) {
        this.id = id;
        this.shortName = shortName;
        this.title = title;
        this.tier = tier;
        this.maxHealth = maxHealth;
        this.attackDamage = attackDamage;
        this.speedMultiplier = speedMultiplier;
        this.auraColor = auraColor;
        this.theme = theme;
    }

    /** "Ашер, Демон Страсти" — полное имя для чата/логов (без цветов). */
    public String fullName() {
        return shortName + ", " + title;
    }

    /**
     * Базовый тип моба для «скина» (Item 19 — присланные игроком текстуры лежат
     * в resourcepack как entity/zombie/husk.png и entity/zombie/drowned.png).
     * Морте — единственный, у кого отдельный узнаваемый скин; остальные восемь
     * делят один и тот же общий «чёрный» скин на другом типе тела, чтобы два
     * вида текстур не конфликтовали на одной модели.
     */
    public EntityType baseType() {
        return this == MORTE ? EntityType.DROWNED : EntityType.HUSK;
    }

    public static BossKind byId(String id) {
        if (id == null) return null;
        for (BossKind kind : values()) {
            if (kind.id.equalsIgnoreCase(id)) return kind;
        }
        return null;
    }
}
