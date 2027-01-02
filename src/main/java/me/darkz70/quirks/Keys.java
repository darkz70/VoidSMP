package me.darkz70.quirks;

import org.bukkit.NamespacedKey;

/** PDC-ключи плагина. */
public final class Keys {

    public static NamespacedKey lockedItem;      // пометка барьеров/бедрока
    public static NamespacedKey effWeakness;     // слабость Инженера применена нами
    public static NamespacedKey effSpeed;        // скорость Бедрока
    public static NamespacedKey effRegen;        // регенерация Бедрока
    public static NamespacedKey sculkHp;         // +2 HP Скалка (модификатор атрибута)
    public static NamespacedKey shardQuirk;      // осколок души: id причуды
    public static NamespacedKey shardLevel;      // осколок души: уровень
    public static NamespacedKey soulMark;        // пометка аллая-души в лабиринте
    public static NamespacedKey brewMark;        // зелья/предметы крафтов: neutral / antidote / fertilizer
    public static NamespacedKey brewLevel;       // самогон: уровень; усиленное зелье: пометка
    public static NamespacedKey brewTarget;      // зелье отключения: id целевой причуды
    public static NamespacedKey focusKey;        // Посох Стихий (старая 6-стихийная магия, причуда «Маг»): можно колдовать
    public static NamespacedKey spellDmg;        // снаряд заклинания: базовый урон
    public static NamespacedKey spellElem;       // снаряд заклинания: стихия
    public static NamespacedKey spellExtra;      // снаряд заклинания: бит-флаги эффектов
    public static NamespacedKey noLoot;          // призванный моб: без дропа
    public static NamespacedKey qpHp;            // временный −2 макс. HP от зелья причуды
    public static NamespacedKey qpPerm;          // перманентный −1 сердце от смерти зелья причуды
    public static NamespacedKey sculkPunishHp;   // перманентный −4 HP: дисциплинарное наказание от главы скалка
    public static NamespacedKey divineHp;        // временный −1 сердце от зелья божества (7 дней)
    public static NamespacedKey spiderHp;        // -2 HP Паука 1 ур. (модификатор атрибута)
    public static NamespacedKey effHero;         // герой деревни Фермера применён нами
    public static NamespacedKey reach;           // инженер: модификатор дальности блока
    public static NamespacedKey zkRole;          // зайцекрол: роль (farmer/guard/elite/resident/tsar)
    public static NamespacedKey zkHome;          // зайцекрол: точка появления "x,y,z"
    public static NamespacedKey zkGen;           // зайцекрол-житель: поколение (с 60)
    public static NamespacedKey zkOrigType;      // зайцекрол: исходный Rabbit.Type до превращения в «убийцу» (ярость)
    public static NamespacedKey zkRodRole;       // удочка зайцекролов: роль, которую она призывает
    public static NamespacedKey zkRodCount;      // удочка зайцекролов: сколько призывов осталось
    public static NamespacedKey saberItem;       // световой меч: метка предмета
    public static NamespacedKey saberSide;       // световой меч: сторона игрока ("light"/"dark")
    public static NamespacedKey saberDecline;    // световой меч: зов тьмы отклонён до (мс)
    public static NamespacedKey saberDamage;     // световой меч: модификатор урона
    public static NamespacedKey saberSpeed;      // световой меч: модификатор скорости атаки
    public static NamespacedKey xyzAbility;       // причуда XYZ (вселение в мобов): id хотбар-способности
    public static NamespacedKey xyzPossessedBy;   // причуда XYZ: UUID админа, который управляет мобом
    public static NamespacedKey superCarrot;     // супер-морковь: метка предмета
    public static NamespacedKey sculkWoodType;   // скалк-древесина: "log"/"leaves"/"planks" на предмете и как маркер блока
    public static NamespacedKey domeMarker;      // скалк-купол: имя купола на каждой BlockDisplay-панели
    public static NamespacedKey customBlockType; // общий реестр кастомных блоков: id типа (CustomBlockType) на BlockDisplay
    public static NamespacedKey engineerFirmware; // инженер: метка предмета «прошивка» для медных големов
    public static NamespacedKey golemOwner;        // медный голем-работник: UUID инженера-хозяина
    public static NamespacedKey golemJob;          // медный голем-работник: "mine" / "kill"
    public static NamespacedKey amphibTrident;     // земноводный: метка усиленного трезубца
    public static NamespacedKey amphibTridentDamage; // земноводный: модификатор урона трезубца
    public static NamespacedKey saberForceNode;     // световой меч: центральный узел «Чувствительность силы» куплен (0/1)
    public static NamespacedKey saberPathDefender;  // световой меч: уровень ветки «Путь Защитника» (0-4)
    public static NamespacedKey saberPathPower;     // световой меч: уровень ветки «Путь Силы» (0-4)
    public static NamespacedKey saberPathDuelist;   // световой меч: уровень ветки «Путь Дуэлянта» (0-4)
    public static NamespacedKey saberPathSide;      // световой меч: уровень ветки «Путь Стороны» (Джедай/Ситх) (0-4)

    // --- Реликвии (#98): шесть особых предметов ---
    public static NamespacedKey relicCover;        // «Обложка конструктора миров» (STRUCTURE_BLOCK): метка предмета
    public static NamespacedKey relicVoidBlock;    // «Блок пустоты» (STRUCTURE_VOID): метка предмета
    public static NamespacedKey relicLavaCore;     // «Лавовое ядро» (MAGMA_BLOCK): метка предмета
    public static NamespacedKey relicPrism;        // «Призма» (PRISMARINE): метка предмета
    public static NamespacedKey relicNevergateMace;     // «Nevergate's Mace» (MACE): метка предмета
    public static NamespacedKey relicNevergateMaceOnce; // «nevergate's mace» (MACE, одноразовая): метка предмета

    // --- Новая система магии Arcana (12 стихий, причуда НЕ нужна) — отдельно от
    //     старой (Element/MagicSystem, снова на причуде MAGE, см. focusKey выше) ---
    public static NamespacedKey arcanaFocus;   // кристалл фокуса наложен на предмет: можно колдовать Арканой
    public static NamespacedKey arcanaBook;    // УСТАРЕЛО: старый формат фолианта (см. ArcanaMigration), не используется для новых предметов
    public static NamespacedKey arcanaFreeBook; // фолиант Арканы: id стихии

    // --- Сапоги фермера: крафт скрыт (ручной матчинг), метки предметов ---
    public static NamespacedKey farmerBoots;   // сапоги фермера: метка предмета (DIAMOND_BOOTS)
    public static NamespacedKey humanMeat;     // человечина: метка предмета (ROTTEN_FLESH)
    public static NamespacedKey witchProvoked; // ведьма уже получила урон от фермера — больше не нейтральна к нему

    // --- Учёный (новая причуда): конверсия стрел в снежки ---
    public static NamespacedKey scientistSnowball; // снежок-замена стрелы: наносит фикс. урон при попадании

    // --- Лупа / Супер лупа: история взаимодействий с блоком ---
    public static NamespacedKey loupeTier; // предмет лупы: 1 = обычная (5 записей), 2 = супер (15 записей)

    // --- Демон Азарта: Око Азарта (сигнальный предмет для Shift+Q / Shift+ПКМ) ---
    public static NamespacedKey demonEye; // метка предмета «Око Азарта»

    // --- Закролнет: золотой слиток-предмет, открывает /zayk (ПКМ) ---
    public static NamespacedKey zaykrolnet; // метка предмета «Закролнет»

    // ---------- боссы (9 демонов грехов) ----------
    public static NamespacedKey bossKind;        // сущность-босс: id BossKind
    public static NamespacedKey bossMinionOwner; // миньон босса: UUID босса-хозяина (строка)
    public static NamespacedKey bossReflectUntil; // Люцифер: до какого millis отражает урон

    // ---------- адские чертики (HellImp) ----------
    public static NamespacedKey hellImpKind;     // чертик: id HellImp.Kind (FAST/BIG/THROWER)
    public static NamespacedKey hellImpOwner;    // брошенные вилы (Trident): UUID чертика-хозяина (строка)

    private Keys() {}

    public static void init(VoidQuirksPlugin plugin) {
        lockedItem = new NamespacedKey(plugin, "locked_item");
        effWeakness = new NamespacedKey(plugin, "eff_weakness");
        effSpeed = new NamespacedKey(plugin, "eff_speed");
        effRegen = new NamespacedKey(plugin, "eff_regen");
        sculkHp = new NamespacedKey(plugin, "sculk_hp");
        shardQuirk = new NamespacedKey(plugin, "shard_quirk");
        shardLevel = new NamespacedKey(plugin, "shard_level");
        soulMark = new NamespacedKey(plugin, "labyrinth_soul");
        brewMark = new NamespacedKey(plugin, "brew_mark");
        brewLevel = new NamespacedKey(plugin, "brew_level");
        brewTarget = new NamespacedKey(plugin, "brew_target");
        focusKey = new NamespacedKey(plugin, "focus_item");
        spellDmg = new NamespacedKey(plugin, "spell_dmg");
        spellElem = new NamespacedKey(plugin, "spell_elem");
        spellExtra = new NamespacedKey(plugin, "spell_extra");
        noLoot = new NamespacedKey(plugin, "summon_no_loot");
        qpHp = new NamespacedKey(plugin, "qp_hp");
        qpPerm = new NamespacedKey(plugin, "qp_perm");
        sculkPunishHp = new NamespacedKey(plugin, "sculk_punish_hp");
        divineHp = new NamespacedKey(plugin, "divine_hp");
        spiderHp = new NamespacedKey(plugin, "spider_hp");
        effHero = new NamespacedKey(plugin, "eff_hero");
        reach = new NamespacedKey(plugin, "engineer_reach");
        zkRole = new NamespacedKey(plugin, "zk_role");
        zkHome = new NamespacedKey(plugin, "zk_home");
        zkGen = new NamespacedKey(plugin, "zk_gen");
        zkOrigType = new NamespacedKey(plugin, "zk_orig_type");
        zkRodRole = new NamespacedKey(plugin, "zk_rod_role");
        zkRodCount = new NamespacedKey(plugin, "zk_rod_count");
        saberItem = new NamespacedKey(plugin, "saber_item");
        saberSide = new NamespacedKey(plugin, "saber_side");
        saberDecline = new NamespacedKey(plugin, "saber_decline");
        saberDamage = new NamespacedKey(plugin, "saber_damage");
        saberSpeed = new NamespacedKey(plugin, "saber_speed");
        xyzAbility = new NamespacedKey(plugin, "xyz_ability");
        xyzPossessedBy = new NamespacedKey(plugin, "xyz_possessed_by");
        superCarrot = new NamespacedKey(plugin, "super_carrot");
        sculkWoodType = new NamespacedKey(plugin, "sculk_wood_type");
        domeMarker = new NamespacedKey(plugin, "dome_marker");
        customBlockType = new NamespacedKey(plugin, "custom_block_type");
        engineerFirmware = new NamespacedKey(plugin, "engineer_firmware");
        golemOwner = new NamespacedKey(plugin, "golem_owner");
        golemJob = new NamespacedKey(plugin, "golem_job");
        amphibTrident = new NamespacedKey(plugin, "amphib_trident");
        amphibTridentDamage = new NamespacedKey(plugin, "amphib_trident_damage");
        saberForceNode = new NamespacedKey(plugin, "saber_force_node");
        saberPathDefender = new NamespacedKey(plugin, "saber_path_defender");
        saberPathPower = new NamespacedKey(plugin, "saber_path_power");
        saberPathDuelist = new NamespacedKey(plugin, "saber_path_duelist");
        saberPathSide = new NamespacedKey(plugin, "saber_path_side");
        relicCover = new NamespacedKey(plugin, "relic_cover");
        relicVoidBlock = new NamespacedKey(plugin, "relic_void_block");
        relicLavaCore = new NamespacedKey(plugin, "relic_lava_core");
        relicPrism = new NamespacedKey(plugin, "relic_prism");
        relicNevergateMace = new NamespacedKey(plugin, "relic_nevergate_mace");
        relicNevergateMaceOnce = new NamespacedKey(plugin, "relic_nevergate_mace_once");
        arcanaFocus = new NamespacedKey(plugin, "arcana_focus");
        arcanaBook = new NamespacedKey(plugin, "arcana_book");
        arcanaFreeBook = new NamespacedKey(plugin, "arcana_free_book");
        farmerBoots = new NamespacedKey(plugin, "farmer_boots");
        humanMeat = new NamespacedKey(plugin, "human_meat");
        witchProvoked = new NamespacedKey(plugin, "witch_provoked");
        scientistSnowball = new NamespacedKey(plugin, "scientist_snowball");
        loupeTier = new NamespacedKey(plugin, "loupe_tier");
        demonEye = new NamespacedKey(plugin, "demon_eye");
        zaykrolnet = new NamespacedKey(plugin, "zaykrolnet");
        bossKind = new NamespacedKey(plugin, "boss_kind");
        bossMinionOwner = new NamespacedKey(plugin, "boss_minion_owner");
        bossReflectUntil = new NamespacedKey(plugin, "boss_reflect_until");
        hellImpKind = new NamespacedKey(plugin, "hell_imp_kind");
        hellImpOwner = new NamespacedKey(plugin, "hell_imp_owner");
    }
}
