package me.darkz70.quirks;

import org.jetbrains.annotations.Nullable;

/** Причуды расколотых душ. */
public enum Quirk {

    ENGINEER("engineer", "Инженер"),
    CAT("cat", "Кот"),
    BEDROCK("bedrock", "Бедрок"),
    AXE("axe", "Топор"),
    SCULK("sculk", "Скалк"),
    FARMER("farmer", "Фермер"),
    AMPHIBIAN("amphibian", "Земноводный"),
    SPIDER("spider", "Паук"),
    SCULK_LEADER("sculk_leader", "Глава скалка"),
    /** Причуда «Учёный» (пока 1 уровень): на льду — скорость+сила, со снежком в
     *  инвентаре превращает стрелы лука в снежки (урон как у 2 стрел), в воде —
     *  грация дельфина + подводное дыхание + крафт «Трезубец глубин» (как у
     *  Земноводного), в аду — 1 урон раз в 10 секунд. См. ScientistListener. */
    SCIENTIST("scientist", "Учёный"),
    /** Отдельная доп. причуда без уровней: открывает доступ к СТАРОЙ 6-стихийной
     *  магии (Element/MagicSystem, меню /mage, фолианты «elem-book-», Посох
     *  Стихий). Это восстановленное (по заказу) исходное поведение: МАГ — причуда
     *  старой системы, а НОВАЯ 12-стихийная Аркана причуды вообще не требует —
     *  доступна любому игроку через Кристалл фокуса, наложенный на предмет
     *  (см. {@link me.darkz70.quirks.arcana.ArcanaSystem}). */
    MAGE("mage", "Маг"),
    /** Техническая причуда 1 уровня: доступ ко всем крафтам плагина.
     *  Не считается в списках, не снимается «все снять»/зельями. */
    ADMIN("admin", "Админ"),
    ADMIN_PRO("admin_pro", "АдминПро"),
    /** Устаревшая техническая причуда — раньше временно открывала старую
     *  6-стихийную магию, пока эта роль была у MAGE. Сейчас не используется ни
     *  одной системой (старая магия снова на MAGE, Аркана вообще без причуды);
     *  оставлена в enum-е только ради обратной совместимости с уже выданными
     *  игрокам причудами в сохранённых данных — не удалять. */
    ADMIN_MAG("admin_mag", "АдминМаг"),
    /** Секретная причуда, выдаётся ТОЛЬКО админом вручную (/quirk set).
     *  Требует предмет «Око Азарта» (см. {@link me.darkz70.quirks.mechanic.DemonAzartaSystem})
     *  в руке для всех жестов: Shift+Q — меню способностей (остановка времени,
     *  перемешать инвентарь цели), Shift+ПКМ по игроку — предложить контракт.
     *  Полная остановка времени (игроки + мобы) открывается со 2 ур. */
    DEMON("demon", "Демон Азарта"),
    /** Причуда «Шон» (1 уровень, просто вкл/выкл): нет урона от падения, нет урона
     *  от взрывов, нет кулдауна на эндер-жемчуг и заряды ветра. См. SeanListener. */
    SEAN("sean", "Шон");

    private final String id;
    private final String display;

    Quirk(String id, String display) {
        this.id = id;
        this.display = display;
    }

    public String id() {
        return id;
    }

    public String display() {
        return display;
    }

    /** Ищет причуду по id на английском или русском. */
    @Nullable
    public static Quirk byName(String input) {
        if (input == null) return null;
        String s = input.trim().toLowerCase();
        for (Quirk q : values()) {
            if (q.id.equals(s) || q.display.toLowerCase().equals(s)) return q;
        }
        return null;
    }
}
