package me.darkz70.voidsmpsculk.spectra;

/**
 * Все числа из ТЗ «Власть Спектры» — в одном месте.
 */
public final class SpectraConfig {

    private SpectraConfig() {}

    public static final int MAX_SOLDIERS = 35;          // макс. бойцов у одного владельца
    public static final int MAX_REGIMENTS = 8;

    // Здоровье — в HP (полсердца = 1 HP). В ТЗ: солдат 20 полусердец, генерал 30.
    public static final double SOLDIER_MAX_HEALTH = 20.0;  // 10 сердец
    public static final double GENERAL_MAX_HEALTH = 30.0;  // 15 сердец
    public static final double OWNER_MAX_HEALTH = 8.0;     // тело владельца: 8 полусердец = 4 сердца

    // Дебаффы владельца, пока держит Власть (амплифайеры 0-based)
    public static final int OWNER_WEAKNESS = 2;        // Weakness III
    public static final int OWNER_MINING_FATIGUE = 0;  // Fatigue I
    public static final int OWNER_SLOWNESS = 0;        // Slowness I

    // РТС
    public static final double RTS_RANGE_HORIZONTAL = 50.0; // смещение вида по горизонтали, блоки
    public static final double RTS_RANGE_VERTICAL = 7.0;    // смещение вида по вертикали, блоки
    public static final long RTS_COIL_DELAY_MS = 10_000L;   // в скручивании: 10с без приказов -> кольцо вокруг владельца
    public static final long SHIFT_SPAM_WINDOW_MS = 2_000L;
    public static final int SHIFT_SPAM_THRESHOLD = 6;       // переключений шифта за окно -> выход из РТС

    // Кулдауны (мс)
    public static final long CD_LEGION_SUMMON = 10L * 60_000L;    // призыв легиона — раз в 10 минут
    public static final long CD_TOTEM = 60L * 60_000L;            // тотем — раз в 1 час
    public static final long CD_GENERAL_RESPAWN = 20L * 60_000L;  // генерал возрождается через 20 минут

    // Блоки: бойцы ломают/ставят в 2 раза медленнее игрока и только в ПВП-контексте
    public static final double BLOCK_SPEED_MULTIPLIER = 0.5;
    public static final double PVP_BLOCK_RADIUS = 24.0; // враг-игрок в этом радиусе -> можно ломать/строить

    // Цены
    public static final int COST_DIAMOND_BLOCK = 1;    // создание бойца
    public static final int COST_GOLDEN_APPLE = 2;
    public static final int COST_EQUIP_DIAMOND = 1;    // алмазный сет: 1 алмаз (+1 тотем в офхенд)
    public static final int COST_EQUIP_NETHERITE = 1;  // незеритовый сет: 1 незеритовый слиток (+3 тотема)

    // Генерал
    public static final String GENERAL_NAME = "Obsessed_Spectra";

    // Тиры снаряжения
    public static final int TIER_NONE = 0;
    public static final int TIER_DIAMOND = 1;
    public static final int TIER_NETHERITE = 2;

    // Режимы РТС
    public static final int MODE_ATTACK = 0;
    public static final int MODE_ESCORT = 1;
    public static final int MODE_RETREAT = 2;
}
