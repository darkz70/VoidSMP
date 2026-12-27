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
     * Полностью кастомная модель (Item 19, после отказа от Husk/Drowned-скинов —
     * игрок прямо отверг их как «просто зомби»): игрок никогда не видит и не
     * слышит настоящего моба-носителя — он невидим и нем, нужен только как
     * хитбокс/ИИ/пути ({@link me.darkz70.quirks.boss.BossManager#spawn}). Видимое
     * тело — отдельная ItemDisplay-сущность с собственной 3D-моделью (как у
     * void_saber_*), которая едет верхом и не связана ни с одним ваниллячьим
     * рендером. Тип носителя подобран «миксом» (не зомби/нежить семейство,
     * чтобы F3/лог боя не выдавали «зомби»): иллагеры с разным ИИ под характер
     * демона — ближний бой (Vindicator) для большинства, обманщик/иллюзии/лук
     * (Illusioner) для тех, чей лор завязан на обман — Аномия (безнравственность),
     * Эрис (раздор) и Морте (притворялся слабее, чем есть на самом деле). Evoker
     * намеренно не используется — его вызов вексов/клинков слишком заметен и
     * выдал бы, что под капотом обычный ваниллячий иллагер.
     */
    public EntityType carrierType() {
        return switch (this) {
            case ANOMIA, ERIS, MORTE -> EntityType.ILLUSIONER;
            default -> EntityType.VINDICATOR;
        };
    }

    /** Ключ модели тела (models/item/&lt;key&gt;.json) — Морте уникален, остальные делят общий. */
    public String bodyModelKey() {
        return this == MORTE ? "demon_body_morte" : "demon_body_common";
    }

    public static BossKind byId(String id) {
        if (id == null) return null;
        for (BossKind kind : values()) {
            if (kind.id.equalsIgnoreCase(id)) return kind;
        }
        return null;
    }
}
