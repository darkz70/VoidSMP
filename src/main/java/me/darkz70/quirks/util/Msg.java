package me.darkz70.quirks.util;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Сообщения из config.yml с &-цветами и простыми %-плейсхолдерами.
 * Если ключа нет в конфиге (старый конфиг у игрока), берётся встроенный дефолт.
 */
public final class Msg {

    private static FileConfiguration cfg;
    private static final Map<String, String> DEFAULTS = new HashMap<>();

    static {
        def("no-permission", "%prefix%&cНедостаточно прав.");
        def("usage", "%prefix%&f/quirk set <игрок> <причуда> [уровень] &8| &f/quirk remove <игрок> &8| &f/quirk info [игрок] &8| &f/quirk list &8| &f/quirk reload");
        def("target-offline", "%prefix%&cИгрок не найден или не в сети.");
        def("invalid-quirk", "%prefix%&cНеизвестная причуда. Доступны: инженер, кот, бедрок, топор, скалк, фермер, земноводный, паук, маг.");
        def("invalid-level", "%prefix%&cУровень должен быть от 1 до 3.");
        def("set-ok", "%prefix%&aИгроку &f%player% &aназначена причуда &d%quirk% &a(ур. &d%level%&a).");
        def("removed", "%prefix%&aПричуда игрока &f%player% &aснята.");
        def("reload-ok", "%prefix%&aКонфиг перезагружен.");
        def("you-got-quirk", "%prefix%&dРасколотая душа отозвалась… в ней что-то дрогнуло.");
        def("you-lost-quirk", "%prefix%&7Что-то в душе истлело и исчезло…");
        def("info-header", "&8&m--------&r &5Причуды %player% &8&m--------");
        def("info-line", "&fПричуда: &d%quirk% &7| &fУровень: &d%level%");
        def("info-notify", "&fОповещения: &d%state%");
        def("info-none", "%prefix%&7У игрока нет причуды.");
        def("list-header", "&8&m-----&r &5Причуды игроков &8&m-----");
        def("list-line", "&f%player% &8— &d%quirks%");
        def("list-empty", "%prefix%&7Причуд ни у кого нет.");
        def("notify-on", "%prefix%&7Оповещения причуд &aвключены&7.");
        def("notify-off", "%prefix%&7Оповещения причуд &cвыключены&7. Включить обратно: /quirk notify");
        def("engineer-meat-denied", "&cЭльфийский желудок не может это переварить!");
        def("axe-sword-craft-denied", "&cТвои руки отталкивают мечи. Крафт невозможен.");
        def("axe-sword-to-stick", "&eМеч в твоём инвентаре рассыпался в палку…");
        def("axe-no-meat", "&2Тебя мутит… твоё тело принимает только мясо.");
        def("axe-hint-2", "&eShift+ЛКМ &fтопором — ярость");
        def("axe-hint-3", "&eShift+ПКМ &f— разрыв пространства &8| &eShift+ЛКМ &f— ярость");
        def("axe-rage-on", "&4Ярость переполняет тебя!");
        def("engineer-golem-need-level", "%prefix%&cПрошивать медных големов умеет только Инженер от 2 уровня.");
        def("engineer-golem-set-mine", "%prefix%&6✦ Голем прошит: теперь он добывает руду рядом и несёт находки тебе.");
        def("engineer-golem-set-kill", "%prefix%&c✦ Голем прошит: теперь он бьёт враждебных мобов рядом.");
        def("engineer-golem-gone", "%prefix%&7Голем куда-то делся…");
        def("axe-rage-cooldown", "&cЯрость остывает: &f%time%&c.");
        def("axe-teleport-cooldown", "&cРывок ещё остывает: &f%time% с.");
        def("axe-teleport-fail", "&cНекуда телепортироваться.");
        def("bedrock-steaks", "%prefix%&7Расколотая душа отзывается: &f+%amount% стейка(-ов)!");
        def("bedrock-aoe", "%prefix%&8Ударная волна души ранила монстров поблизости!");
        def("bedrock-immortal", "%prefix%&8Душа вспыхивает ядром — ты неуязвим!");
        def("sculk-denied", "&2Плоть отторгает это…");
        def("shard-given", "%prefix%&aОсколок души &d%quirk% &aур. &d%level% &aвыдан игроку &f%player%&a.");
        def("shard-used", "%prefix%&dОсколок души вливается в тебя… душа отозвалась.");
        def("shard-weaker", "%prefix%&7Твоя душа уже носит эту причуду (или сильнее). Осколок сохранён.");
        def("soul-freed", "&d✦ &b%player% &dосвободил душу из клетки лабиринта! Она оставила осколок…");
        def("pack-link", "%prefix%&bРесурспак VoidSMP: &f%link%\n%prefix%&7Пропиши ссылку в server.properties в строку &fresource-pack=&7 и перезапусти.");
        def("pack-status-ready", "%prefix%&aАвто-раздача ресурспака: готова (игроки получают пак автоматически при входе).");
        def("pack-status-not-ready", "%prefix%&cАвто-раздача ресурспака: НЕ готова (скачать пак с GitHub не вышло — смотри варнинги в консоли). Попробуй &f/quirk pack retry&c.");
        def("pack-retry-started", "%prefix%&bЗапускаю повторную попытку скачать ресурспак... Результат смотри в консоли через пару секунд (или снова набери /quirk pack).");
        def("pack-retry-disabled", "%prefix%&cАвто-раздача ресурспака выключена в config.yml (resourcepack.enabled: false).");
        def("lab-world-ready", "%prefix%&6Мир принят как есть. Туда — /quirk lab tp.");
        def("lab-building", "%prefix%&5Начинаю строить лабиринт душ в мире &f%world%&5… не выключай сервер.");
        def("lab-created", "%prefix%&6Чистый void-мир '%world%' создан. Загрузи туда свой лабиринт!");
        def("lab-exists", "%prefix%&eЛабиринт уже построен. Телепорт: /quirk lab tp");
        def("zayce-spawned", "%prefix%&6Зайцекрол (%role%) призван.");
        def("zayce-colony", "%prefix%&6Колония зайцекролов разбита прямо здесь.");
        def("zayce-purged", "%prefix%&6Зайцекролов отправлено в морку: &f%count%");
        def("info-self-only", "%prefix%&cПро чужие причуды спрашивай у них самих. Ты можешь только про себя: /quirk info");
        def("toggle-sleep", "%prefix%&7Причуда &f%quirk% &7уложена спать.");
        def("toggle-awake", "%prefix%&aПричуда &f%quirk% &aпробудилась.");
        def("sit-on", "%prefix%&aТы сел. Встать — Shift.");
        def("lie-on", "%prefix%&aТы прилёг. Встать — Shift.");
        def("stand", "%prefix%&7Ты встал.");
        def("leader-offers", "%prefix%&eПредложения: %state%");
        def("leader-offers-off", "%prefix%&cСначала включи предложения (кнопка в этом же меню).");
        def("leader-offer-sent", "%prefix%&5Приглашение отправлено игроку %player%.");
        def("leader-invite-accepted", "%prefix%&5Скалк принят: добровольно и навсегда.");
        def("leader-invite-notify", "%prefix%&5%player% принял Скалка.");
        def("leader-punish", "&5−4 сердца навсегда: дисциплинарное наказание от главы скалка.");
        def("leader-punish-done", "%prefix%&5%player% наказан (−4 HP навсегда, снимается только вместе со Скалком).");
        def("leader-upgrade", "&dГлава скалка повышает твой уровень до %level%!");
        def("leader-upgrade-done", "%prefix%&dУровень %player% поднят. Следующий — через 24 ч.");
        def("leader-upgrade-cd", "%prefix%&cПовышать можно раз в 24 часа.");
        def("leader-upgrade-max", "%prefix%&cУ него уже максимальный уровень.");
        def("leader-strip-confirm", "%prefix%&4Подтверждение %count%/3 — снять Скалка с игрока?");
        def("leader-stripped", "&5У тебя отняли Скалка. Тень покидает тело…");
        def("leader-stripped-done", "%prefix%&4Скалк снят с %player%.");
        def("politics-saved", "%prefix%&aЗаписано.");
        def("politics-removed", "%prefix%&cУдалено: %name%.");
        def("zayce-party-set", "%prefix%&eПартия депутатов: &f%party%");
        def("lab-prebuilt", "%prefix%&6Готовый мир принят: лабиринт не строим, используем ваш.");
        def("lab-back", "%prefix%&6Возврат из недр завершён. Добро пожаловать наверх!");
        def("lab-no-world", "%prefix%&cЛабиринт ещё не создан. Сначала /quirk lab create");
        def("lab-tp", "%prefix%&dТы входишь в лабиринт душ…");
        def("arena-created", "%prefix%&bОбычный мир '%world%' создан, граница %size%×%size% блоков. Телепорт: /quirk arena tp");
        def("arena-exists", "%prefix%&eМир арены уже создан. Телепорт: /quirk arena tp");
        def("arena-no-world", "%prefix%&cАрена ещё не создана. Сначала /quirk arena create");
        def("arena-tp", "%prefix%&bТы входишь в арену…");
        def("arena-back", "%prefix%&bВозврат из арены завершён.");
        def("title-engineer-redstone", "&cРедстоуна поблизости: &f%count%");
        def("title-engineer-tnt", "&4ТНТ рядом: &c%count%");
        def("title-cat-water", "&bВоды поблизости: &f%count%");
        def("cat-arrow-dodge", "&b✦ Кошачья реакция: стрела прошла мимо!");
        // v0.6.0 — крафты, Фермер, Земноводный, Паук
        def("antidote-cured", "%prefix%&2Антидот жжёт вены… чужеродное покидает твоё тело!");
        def("antidote-none", "%prefix%&7Горьковато. Но и изгонять нечего.");
        def("farmer-raw-denied", "&eСырое! Это нужно пожарить.");
        def("farmer-craft-denied", "&cТвоим рукам этот рецепт не подвластен.");
        def("engineer-firmware-craft-denied", "&cПрошивку медных големов умеет собрать только Инженер (от 2 ур.).");
        def("amphib-trident-craft-denied", "&cТрезубец глубин умеет собрать только Земноводный.");
        def("spider-meat-denied", "&cЭто тело питается только мясом!");
        def("spider-webs-hint", "&eShift + ПКМ мечом &f— выстрел паутиной &8(&7нужно 9 паутины&8)");
        def("spider-webs-cooldown", "&cПаутинные железы отдыхают: &f%time%&c.");
        def("spider-webs-none", "&cНужно минимум 9 блоков паутины в инвентаре!");
        def("spider-webs-cast", "&8*фшш* &7Паутина выпущена!");
        def("amph-armor-denied", "&bНезерит тянет тебя на дно — броня соскальзывает!");

        // v1.0 — магия
        def("arcana-no-quirk", "%prefix%&7Аркана причуды не требует — наложи &dКристалл фокуса&7 на предмет.");
        def("arcana-no-element", "%prefix%&7Ты ещё не изучил ни одной стихии Арканы. Прочти фолиант.");
        def("arcana-learned", "%prefix%&dАркана отозвалась! %emoji% &f%element% &dтеперь твоя. Shift+Q — смена стихии.");
        def("arcana-already", "%prefix%&7Ты уже изучил &f%element%&7.");
        def("arcana-need-20", "%prefix%&cВторую стихию можно изучить только когда одна из твоих достигла 20 ур.");
        def("arcana-bar", "%emoji% %element% &8| &dМана %mana%/%max% &8| &f%spell%");
        def("arcana-no-other", "%prefix%&7Других изученных стихий Арканы нет.");
        def("arcana-switched", "%prefix%&dАктивная стихия: %emoji% &f%element%&d.");
        def("arcana-cooldown", "%prefix%&7Заклинание остывает: &f%time%с&7.");
        def("arcana-no-mana", "%prefix%&cМаны не хватает — нужно %need%.");
        def("arcana-spell-locked", "&8Заклинание &7%spell% &8откроется на %level% ур. стихии.");
        def("arcana-level-up", "%prefix%&d✦ Уровень стихии %element%: &f%level%&d!");
        def("arcana-book-weak", "&cЭта книга прокачки слишком сильна для тебя. Нужен уровень Арканы %min%+.");
        def("arcana-book-capped", "&6Эта книга больше не поднимет уровень Арканы (предел &e%max%&6). Ищи книгу старше.");
        def("arcana-menu-title", "%emoji% Аркана: %element%");
        def("magic-no-mage", "&7Ты ещё не ощутил стихию. Найди книгу стихии…");
        def("magic-bar", "%emoji% %element% &8| &bМана %mana%/%max% &8| &f%spell%");
        def("magic-learned", "&dСтихия отозвалась! %emoji% &f%element% &dстала твоей. &7ПКМ — каст, Q/F — смена, Shift+F — меню.");
        def("magic-already-element", "&7Твоя душа уже слушает: &f%element%&7. Смена — только зельем переквалификации.");
        def("magic-need-four-books", "&cСвет и тьма смиряются только теми, кто держит &f4 книги&c других стихий.");
        def("mage-need-quirk", "%prefix%&cСтарая магия (книги стихий, Посох Стихий, /mage) доступна только причуде «Маг».");
        def("magic-book-weak", "&cЭта книга слишком сильна для тебя. Нужен уровень магии %min%+.");
        def("magic-level-up", "&b✦ Уровень магии: &f%level%&b!");
        def("magic-spell-locked", "&8Заклинание &7%spell% &8откроется на %level% уровне магии.");
        def("magic-cooldown", "&7Заклинание остывает: &f%time%с&7.");
        def("magic-no-mana", "&cМаны не хватает — нужно %need%.");
        def("magic-dome-suppressed", "&3✦ &7Скалк-купол подавляет эту магию. Работают только Тьма и Свет.");
        def("magic-quirks-back", "&7Отголоски чужих душ рассеялись. Ты снова собой.");
        def("magic-flight-end", "&7Крылья магии угасают… плавное снижение.");
        def("magic-menu-title", "%emoji% Заклинания: %element%");
        def("magic-menu-item", "%emoji% &f%spell% %state%");
        def("magic-usage", "&f/magic &8— меню заклинаний &8| &f/magic book <стихия> [игрок] &8| &f/magic upbook <1-5> [игрок] &8| &f/magic brew <тег> [игрок] &8| &f/magic set <игрок> <element|level|mana> <значение>");
        def("magic-bad-element", "&cНеизвестная стихия. Доступны: fire, water, wind, earth, dark, light.");
        def("magic-book-given", "&aКнига стихии &d%element% &aвыдана игроку &f%player%&a.");
        def("magic-brew-given", "&aЗелье &d%brew% &aвыдано игроку &f%player%&a.");
        def("magic-bad-brew", "&cНеизвестный тег зелья. См. таб-комплит.");
        def("magic-set-ok", "&aМагия игрока &f%player% &aобновлена.");
        def("magic-cast-fire3", "&cТвоя кожа дышит жаром — огненная аура!");
        def("magic-cast-fire4", "&6Огонь больше не тронет тебя (10 минут).");
        def("magic-cast-fire5", "&6Ты — огненный профи: жар в крови, удары вдвойне!");
        def("magic-cast-fire6", "&4Семь блейзов отвечают на зов!");
        def("magic-cast-water3", "&bЛёд стынет вокруг тебя.");
        def("magic-cast-water4", "&bВода теперь твой дом (10 минут).");
        def("magic-cast-water6", "&dГлубины делятся своей силой.");
        def("magic-cast-wind3", "&fВетер подхватывает твои шаги.");
        def("magic-cast-wind4", "&fПадение больше не страшно (5 минут).");
        def("magic-cast-wind6", "&fПорабощённая буря несёт тебя к небу!");
        def("magic-cast-earth1", "&7Каменный кулак заряжен — следующий удар сокрушит.");
        def("magic-cast-earth3", "&7Каменная аура окружила тебя.");
        def("magic-cast-earth4", "&7Ты твёрд, как сама порода (5 минут).");
        def("magic-cast-earth6", "&8Земля встаёт стеной!");
        def("magic-cast-dark2", "&5Твои руки касаются теней.");
        def("magic-cast-dark3", "&5Тьма прячет тебя от чужих глаз (10 минут).");
        def("magic-cast-dark4", "&5Тени укрывают — четверть ударов пройдёт мимо.");
        def("magic-cast-dark5", "&5Твои теневые копии дублируют удары!");
        def("magic-cast-light3", "&eАура света жжёт нежить вокруг (30 с).");
        def("magic-cast-light4", "&eСвет защищает твой разум (5 минут).");
        def("magic-cast-light5", "&eСветовой щит: поглощает до 20 урона (30 с).");
        // v1.0 — зелья
        def("potion-quirk-away", "&8Что-то внутри тебя растворилось в тишине…");
        def("potion-nothing", "&7Прошло сквозь тебя, ничего не найдя.");
        def("potion-soul-stir", "&5Что-то вибрирует из глубин… твоя душа отзывается.");
        def("potion-samogon", "&6Самогон ур. %level% &7— горит, но живёшь.");
        def("potion-deny", "&8Всё хорошее смыто.");
        def("potion-confirm", "&fВсё плохое смыто.");
        def("potion-life", "&cЖизнь пульсирует в тебе!");
        def("potion-limit", "&cТело не выдержит ещё одну дозу так скоро.");
        def("potion-watch", "&8Зелье смотрит, справишься ли ты… (60 с)");
        def("potion-noharm-strike", "&4&lТы ослаб — зелье вреда отомстило!");
        def("potion-norestore-gift", "&2&lТы выстоял без лечения — восстановление отвечает!");
        def("potion-fly", "&fВосемь секунд — и ты птица!");
        def("potion-god", "&6&lТы бог. Две минуты.");
        def("potion-god-price", "&c&lРасплата: −2 максимального здоровья на 7 дней…");
        def("potion-berserk", "&4&lЯРОСТЬ БЕЗ БОЛИ!");
        def("potion-qp-short", "&dНа десять секунд ты — всё и каждый…");
        def("potion-qp-warn", "&4Глоток №%count% за полчаса. Душа рвётся: −2 макс. здоровья на 5 минут!");
        def("potion-qp-death", "&4&lДУША ЛОПНУЛА. &c&oСердце навсегда слабее…");
        def("potion-qp-ban", "&8&oТвоя душа навсегда безмолвна для этого зелья.");
        def("potion-return", "&bЧистый лист. Всё, что наслоила магия душ, смыто.");
        def("potion-retrain", "&eСтихия забыта. Можно начать магию заново.");
        def("potion-demagic", "&5Волна притупления расходится от тебя…");
        def("potion-demagic-hit", "&5Твой уровень магии осыпался на единицу.");
        def("potion-grandsam", "&6Великий самогон вскипает в жилах!");
        def("sleep-locked", "%prefix%&5Что-то могущественное не даёт вам уснуть.");
        def("gaid-given", "&aКнига-гайд открыта. Приятного чтения.");
        def("gaid-player-only", "&cТолько из игры.");
    }

    private Msg() {}

    private static void def(String path, String text) {
        DEFAULTS.put(path, text);
    }

    public static void init(JavaPlugin plugin) {
        cfg = plugin.getConfig();
    }

    /** Компонент из messages.<path>. repl — пары "ключ", "значение". */
    public static Component comp(String path, String... repl) {
        String raw = cfg.getString("messages." + path);
        if (raw == null) raw = DEFAULTS.getOrDefault(path, path);
        raw = raw.replace("%prefix%", cfg.getString("prefix", ""));
        for (int i = 0; i + 1 < repl.length; i += 2) {
            raw = raw.replace(repl[i], repl[i + 1]);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
    }

    /** Окраска произвольной строки &-кодами. */
    public static Component color(String input) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(input);
    }

    private static final int LORE_WRAP_WIDTH = 40;

    /**
     * Разбивает длинную строку лора на несколько строк (слова не рвутся), чтобы
     * произвольный пользовательский текст (биография, примечание, описание
     * партии и т.п.) не вылезал за край экрана одной сплошной строкой — именно
     * так ломался тултип «Родословная царей», когда у прошлого царя была
     * длинная биография. Ведущие &-коды строки (их может быть несколько подряд,
     * например «&a&l») сохраняются и повторяются в начале каждой перенесённой
     * строки, чтобы цвет/стиль не терялся после переноса.
     */
    public static java.util.List<String> wrapLore(String line) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (line == null || line.isEmpty()) {
            out.add(line == null ? "" : line);
            return out;
        }
        StringBuilder prefix = new StringBuilder();
        int i = 0;
        while (i + 1 < line.length() && line.charAt(i) == '&') {
            prefix.append(line, i, i + 2);
            i += 2;
        }
        String text = line.substring(i);
        String[] words = text.split(" ");
        StringBuilder cur = new StringBuilder();
        for (String word : words) {
            if (cur.length() > 0 && cur.length() + 1 + word.length() > LORE_WRAP_WIDTH) {
                out.add(prefix + cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(word);
        }
        out.add(prefix + cur.toString());
        return out;
    }

    public static void send(CommandSender to, String path, String... repl) {
        to.sendMessage(comp(path, repl));
    }
}
