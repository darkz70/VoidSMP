package me.darkz70.quirks.command;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.magic.Element;
import me.darkz70.quirks.util.Msg;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;


/**
 * /gaid → «Эффекты»: сценические явления на месте админа —
 * адские разломы, гром и молнии, страх и глобальный страх, демон азарта
 * (призыв/вкл-выкл/интервал). «Скалк острова» — отдельная вкладка
 * (см. {@link #openIslands(Player)}), вынесена из общего меню эффектов.
 */
public final class GaidFx implements Listener {

    private final VoidQuirksPlugin plugin;

    /** Корень «Эффектов»: выбор категории по стихии + «Переключатели» + «Абсолютная». */
    private record CategoryHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 27, Component.empty());
        }
    }

    /** Глобальные переключатели (9 глаз / красное небо / демон / сон). */
    private record TogglesHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 27, Component.empty());
        }
    }

    /** Список эффектов одной категории (стихия или «Абсолютная») со страницами. */
    private static final class EffectsHolder implements InventoryHolder {
        final List<FxEntry> entries;
        final int page;
        final int pages;
        @Nullable
        final me.darkz70.quirks.magic.Element category;
        Inventory inv;

        EffectsHolder(List<FxEntry> entries, int page, int pages, @Nullable me.darkz70.quirks.magic.Element category) {
            this.entries = entries;
            this.page = page;
            this.pages = pages;
            this.category = category;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    /** Одна карточка эффекта: иконка/название/лор, стихии-теги и само действие. */
    private record FxEntry(Material icon, String name, List<String> lore,
            java.util.Set<me.darkz70.quirks.magic.Element> elements,
            java.util.function.Consumer<Player> action) {
    }

    /** Отдельная вкладка «Скалк острова» — своё меню, своя клавиатура кликов. */
    private record IslandsHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 27, Component.empty());
        }
    }

    public GaidFx(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    // =====================================================================
    //  КАТЕГОРИИ ЭФФЕКТОВ ПО СТИХИЯМ
    //  Каждый эффект размечен набором стихий (Element); если эффект
    //  относится сразу к нескольким — он показывается в КАЖДОЙ из них.
    //  «Абсолютная» категория — это вообще все эффекты разом.
    // =====================================================================

    private static final int FX_PER_PAGE = 45;

    /** Корень «Эффектов»: выбор категории. */
    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(new CategoryHolder(), 27,
                Msg.color("&5Эффекты — выбери категорию"));
        inv.setItem(10, btn(Material.MAGMA_CREAM, "&c&lОгонь / Ад",
                "&7Разломы, лава, адские явления.",
                "&7Эффектов: &f" + countFor(Element.FIRE)));
        inv.setItem(11, btn(Material.PRISMARINE_CRYSTALS, "&b&lВода",
                "&7Приливы, дожди, глубинные явления.",
                "&7Эффектов: &f" + countFor(Element.WATER)));
        inv.setItem(12, btn(Material.PHANTOM_MEMBRANE, "&f&lВетер / Гроза",
                "&7Молнии, шторм, порывы ветра.",
                "&7Эффектов: &f" + countFor(Element.WIND)));
        inv.setItem(13, btn(Material.COBBLED_DEEPSLATE, "&6&lЗемля",
                "&7Землетрясения, камень, разломы почвы.",
                "&7Эффектов: &f" + countFor(Element.EARTH)));
        inv.setItem(14, btn(Material.SCULK, "&5&lТьма",
                "&7Страх, пустота, скалк-явления.",
                "&7Эффектов: &f" + countFor(Element.DARK)));
        inv.setItem(15, btn(Material.GLOWSTONE, "&e&lСвет",
                "&7Сияние, небесные послания, благословения.",
                "&7Эффектов: &f" + countFor(Element.LIGHT)));
        inv.setItem(20, btn(Material.NETHER_STAR, "&d&l✦ Абсолютная ✦",
                "&7ВООБЩЕ ВСЕ эффекты из ВСЕХ категорий разом,",
                "&7без разбора по стихиям.",
                "&7Эффектов: &f" + allEntries().size()));
        inv.setItem(22, btn(Material.LEVER, "&a&lПереключатели",
                "&79 глаз / красное небо / демон азарта / сон —",
                "&7глобальные режимы на весь сервер.",
                "&7Открыть отдельным меню."));
        inv.setItem(24, btn(Material.NAUTILUS_SHELL, "&b&l✦ Трейлы (частицы)",
                "&7Косметический след частиц за игроком.",
                "&7Чисто визуально, без влияния на геймплей.",
                "&7Открыть отдельным меню."));
        inv.setItem(4, btn(Material.ARROW, "&7&lНазад"));
        player.openInventory(inv);
    }

    /**
     * Трейлы частиц — КОСМЕТИЧЕСКАЯ НАГРАДА, выдаётся админом ОДНОМУ конкретному
     * игроку за раз, а не самовыбор для всех и не глобальный тумблер «только у
     * админов» (по заявке Лёши: «надо чтобы давались 1 игроку, а не на всех либо
     * на админов»). Поэтому вход сюда только из /gaid → Эффекты (админ) →
     * «✦ Трейлы (частицы)»: сперва список игроков ({@link #openTrailTargets}),
     * затем редактор трейла ({@link #openTrailEditor}) для ВЫБРАННОГО игрока —
     * самостоятельно назначить себе трейл обычный игрок больше не может.
     */
    private record TrailTargetsHolder() implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 54, Component.empty());
        }
    }

    /** target — игрок, чей трейл редактируется. */
    private record TrailHolder(java.util.UUID target) implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return Bukkit.createInventory(this, 54, Component.empty());
        }
    }

    /** Список онлайн-игроков — выбрать, кому выдать/снять трейл. */
    public void openTrailTargets(Player admin) {
        Inventory inv = Bukkit.createInventory(new TrailTargetsHolder(), 54,
                Msg.color("&b✦ Трейлы — выбери игрока"));
        int slot = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (slot >= 45) break;
            me.darkz70.quirks.PlayerData data = plugin.storage().get(online.getUniqueId());
            String current = data == null ? null : data.particleTrail();
            me.darkz70.quirks.mechanic.ParticleTrail trail = current == null ? null
                    : me.darkz70.quirks.mechanic.ParticleTrail.byId(current);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(org.bukkit.inventory.meta.SkullMeta.class, meta -> {
                meta.setOwningPlayer(online);
                meta.displayName(Msg.color("&f" + online.getName()));
                meta.lore(List.of(Msg.color(trail != null ? "&aТрейл: " + trail.display() : "&7Трейла нет")));
            });
            inv.setItem(slot++, head);
        }
        inv.setItem(49, btn(Material.ARROW, "&7&lНазад"));
        admin.openInventory(inv);
    }

    @EventHandler(ignoreCancelled = false)
    public void onTrailTargetClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TrailTargetsHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player admin)) return;
        if (event.getRawSlot() == 49) {
            open(admin);
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;
        if (!(clicked.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta skull)
                || skull.getOwnerProfile() == null) return;
        Player target = Bukkit.getPlayer(skull.getOwnerProfile().getUniqueId());
        if (target == null) {
            admin.sendMessage(Msg.color("&cИгрок уже офлайн."));
            return;
        }
        openTrailEditor(admin, target);
    }

    /**
     * Меню выбора трейла частиц ДЛЯ ЦЕЛЕВОГО игрока (не для себя — выдаёт админ).
     * #8: набор трейлов разросся до 30+ — меню на 54 слота (иконки в 9..44,
     * до 36 трейлов без страниц), «Выключить» на 4, «Назад» на 49.
     */
    private void openTrailEditor(Player admin, Player target) {
        Inventory inv = Bukkit.createInventory(new TrailHolder(target.getUniqueId()), 54,
                Msg.color("&b✦ Трейл: &f" + target.getName()));
        me.darkz70.quirks.PlayerData data = plugin.storage().get(target.getUniqueId());
        String current = data == null ? null : data.particleTrail();
        inv.setItem(4, btn(Material.BARRIER, "&c&lВыключить",
                "&7Убрать трейл у этого игрока.",
                current == null ? "&aСейчас выключено" : "&7Клик — выключить"));
        me.darkz70.quirks.mechanic.ParticleTrail[] trails = me.darkz70.quirks.mechanic.ParticleTrail.values();
        for (int i = 0; i < trails.length && 9 + i < 45; i++) {
            me.darkz70.quirks.mechanic.ParticleTrail t = trails[i];
            boolean selected = t.id().equals(current);
            inv.setItem(9 + i, btn(t.icon(), (selected ? "&a✔ " : "") + t.display(),
                    selected ? "&aВключено у игрока" : "&eКлик — выдать"));
        }
        inv.setItem(49, btn(Material.ARROW, "&7&lНазад"));
        admin.openInventory(inv);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTrailClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TrailHolder trailHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player admin)) return;
        int slot = event.getRawSlot();
        if (slot == 49) {
            openTrailTargets(admin);
            return;
        }
        Player target = Bukkit.getPlayer(trailHolder.target());
        if (target == null) {
            admin.sendMessage(Msg.color("&cИгрок уже офлайн."));
            openTrailTargets(admin);
            return;
        }
        me.darkz70.quirks.PlayerData data = plugin.arcana().dataOrCreate(target);
        if (slot == 4) {
            data.particleTrail(null);
        } else if (slot >= 9 && slot < 45) {
            me.darkz70.quirks.mechanic.ParticleTrail[] trails = me.darkz70.quirks.mechanic.ParticleTrail.values();
            int idx = slot - 9;
            if (idx < 0 || idx >= trails.length) return;
            data.particleTrail(trails[idx].id());
        } else {
            return;
        }
        plugin.storage().save();
        admin.playSound(admin.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6f, 1.3f);
        openTrailEditor(admin, target);
    }

    /** #1: цикл допустимых значений частоты трейлов частиц (тиков между спавнами). */
    private static int nextTrailInterval(int current) {
        int[] steps = {2, 4, 6, 10, 20, 40};
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == current) return steps[(i + 1) % steps.length];
        }
        return steps[0];
    }

    /** #1: цикл допустимых значений количества частиц трейла за один спавн. */
    private static int nextTrailCount(int current) {
        int[] steps = {1, 2, 3, 5, 8, 12};
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == current) return steps[(i + 1) % steps.length];
        }
        return steps[0];
    }

    private int countFor(Element element) {
        int n = 0;
        for (FxEntry entry : allEntries()) {
            if (entry.elements().contains(element)) n++;
        }
        return n;
    }

    /** Глобальные переключатели: 9 глаз / красное небо / демон / сон. */
    public void openToggles(Player player) {
        Inventory inv = Bukkit.createInventory(new TogglesHolder(), 27,
                Msg.color("&5Эффекты: переключатели (глобально, весь сервер)"));
        boolean demonOn = plugin.getConfig().getBoolean("demon.enabled", true);
        int demonInt = plugin.getConfig().getInt("demon.interval-minutes", 10);
        boolean eyesOn = plugin.skyEffects().eyesEnabled();
        boolean redOn = plugin.skyEffects().redEnabled();
        boolean sleepLocked = plugin.sleepLock().sleepDisabled();
        fx(inv, 10, eyesOn ? Material.ENDER_EYE : Material.GLASS_BOTTLE,
                eyesOn ? "&4&l9+1 глаз в небе: &aВКЛ" : "&4&l9+1 глаз в небе: &cВЫКЛ",
                "&7ГЛОБАЛЬНО для ВСЕХ игроков — 9 гигантских красных глаз",
                "&7по кругу + 1 ЕЩЁ БОЛЬШЕ строго по центру над головой,",
                "&7вместо звёзд, всегда смотрят прямо на игрока.",
                "&7Работает, пока не выключишь. Клик — переключить.");
        fx(inv, 11, redOn ? Material.RED_STAINED_GLASS : Material.GLASS,
                redOn ? "&c&lКрасное небо: &aВКЛ" : "&c&lКрасное небо: &cВЫКЛ",
                "&7ГЛОБАЛЬНО для ВСЕХ игроков — багровое зарево в небе",
                "&7над головой + медленный красный пепельный дождь.",
                "&7Работает, пока не выключишь. Клик — переключить.");
        fx(inv, 12, Material.WITHER_SKELETON_SKULL,
                "&4&lПризвать демона &8(заглушка)",
                "&7Фигура демона (чёрный череп + тёмная ряса, светится",
                "&7контуром) появится в 2.5 блоках &fПЕРЕД ТОБОЙ&7 — не в",
                "&7упор, чтобы было видно, — в тёмных и адских частицах.",
                "&7Живёт ~60 секунд. Никаких сообщений в чат.");
        fx(inv, 13, demonOn ? Material.REDSTONE_TORCH : Material.DEAD_BUSH,
                demonOn ? "&5&lДемон азарта: &aВКЛ" : "&5&lДемон азарта: &cВЫКЛ",
                "&7Пассивный силуэт не ближе 20 блоков от игроков,",
                "&7тёмные+адские частицы (без скалка), без чата.",
                "&7Клик — переключить.");
        fx(inv, 14, Material.CLOCK,
                "&5&lИнтервал демона: &f" + demonInt + " мин",
                "&7Клик — цикл: 5 → 10 → 15 → 20 → 30 → 60 минут.",
                "&7Новый интервал применяется сразу.");
        fx(inv, 15, sleepLocked ? Material.RED_BED : Material.WHITE_BED,
                sleepLocked ? "&c&lМожно спать: &cВЫКЛ" : "&a&lМожно спать: &aВКЛ",
                "&7ГЛОБАЛЬНО для ВСЕХ игроков — пока выключено,",
                "&7никто не ляжет спать: кровать отклонит попытку",
                "&7с сообщением «Что-то могущественное не даёт вам уснуть».",
                "&7Клик — переключить.");
        // #1: настройки трейлов частиц — частота/количество — НЕ хардкод. Кому именно
        // включён трейл — решается индивидуально через выдачу (Эффекты → Трейлы), а не
        // глобальным тумблером (убран по заявке Лёши: «1 игроку, а не на всех/админов»).
        int trailInterval = plugin.getConfig().getInt("particle-trails.interval-ticks", 6);
        int trailCount = plugin.getConfig().getInt("particle-trails.count", 3);
        fx(inv, 19, Material.CLOCK,
                "&b&lЧастота трейлов: &fраз в " + trailInterval + " тик." + (trailInterval == 1 ? "" : "а"),
                "&7Клик — цикл: 2 → 4 → 6 → 10 → 20 → 40 тиков.",
                "&7Меньше = чаще (чаще = больше нагрузка на сервер).");
        fx(inv, 20, Material.BLAZE_POWDER,
                "&b&lЧастиц за раз: &f" + trailCount,
                "&7Клик — цикл: 1 → 2 → 3 → 5 → 8 → 12.",
                "&7Сколько частиц спавнится у игрока за один тик трейла.");
        inv.setItem(4, btn(Material.ARROW, "&7&lНазад"));
        player.openInventory(inv);
    }

    /** Открыть список эффектов категории (null — «Абсолютная», все эффекты). */
    public void openCategory(Player player, @Nullable Element category) {
        openCategoryPage(player, category, 0);
    }

    private void openCategoryPage(Player player, @Nullable Element category, int page) {
        List<FxEntry> filtered = new ArrayList<>();
        for (FxEntry entry : allEntries()) {
            if (category == null || entry.elements().contains(category)) filtered.add(entry);
        }
        int pages = Math.max(1, (filtered.size() + FX_PER_PAGE - 1) / FX_PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        EffectsHolder holder = new EffectsHolder(filtered, page, pages, category);
        String title = category == null ? "&d✦ Абсолютная ✦" : categoryTitle(category);
        Inventory inv = Bukkit.createInventory(holder, 54,
                Msg.color(title + " &8(&e" + (page + 1) + "&7/&e" + pages + "&8)"));
        holder.inv = inv;
        int start = page * FX_PER_PAGE;
        for (int slot = 0; slot < FX_PER_PAGE && start + slot < filtered.size(); slot++) {
            FxEntry entry = filtered.get(start + slot);
            inv.setItem(slot, btn(entry.icon(), entry.name(), entry.lore().toArray(new String[0])));
        }
        if (page > 0) inv.setItem(45, btn(Material.ARROW, "&7← страница " + page));
        inv.setItem(49, btn(Material.BARRIER, "&7← к категориям"));
        if (page < pages - 1) inv.setItem(53, btn(Material.ARROW, "&7страница " + (page + 2) + " →"));
        player.openInventory(inv);
    }

    private String categoryTitle(Element element) {
        return switch (element) {
            case FIRE -> "&c&lОгонь / Ад";
            case WATER -> "&b&lВода";
            case WIND -> "&f&lВетер / Гроза";
            case EARTH -> "&6&lЗемля";
            case DARK -> "&5&lТьма";
            case LIGHT -> "&e&lСвет";
        };
    }


    // ---------- отдельная вкладка: острова и рощи ----------

    /**
     * «Острова и рощи» (скалк-острова + Зароликобиом) — вынесено из общего меню
     * «Эффекты» в свою вкладку /gaid, чтобы не мешать со сценическими эффектами
     * (разломы/гроза/демон и т.д.).
     */
    public void openIslands(Player player) {
        Inventory inv = Bukkit.createInventory(new IslandsHolder(), 27,
                Msg.color("&2Острова и рощи (на месте админа)"));
        fx(inv, 11, Material.SCULK, "&2&lОстров: &aМаленький",
                "&7Радиус ~16, растёт из-под земли за пару секунд,",
                "&73 дерева (скалк- или костяные). Скалк-трава прорастает визер-розами.");
        fx(inv, 12, Material.SCULK_SENSOR, "&2&lОстров: &aСредний",
                "&7Радиус ~32, растёт дольше и мощнее трясёт,",
                "&77 деревьев (скалк-/костяные вперемешку).");
        fx(inv, 13, Material.SCULK_SHRIEKER, "&2&lОстров: &aБольшой",
                "&7Радиус ~70, самый долгий и зрелищный рост,",
                "&716 деревьев, последний всплеск — крик шрайкера.");
        fx(inv, 14, Material.ECHO_SHARD, "&3&lСкалк-цитадель",
                "&7Радиус ~45, трава темнее обычного скалк-острова,",
                "&7свой биом (ещё более мрачные туман/вода/небо).");
        fx(inv, 15, Material.CHERRY_SAPLING, "&d&lЗароликобиом",
                "&7Радиус ~26, розовая роща из настоящих вишнёвых",
                "&7деревьев, свой биом (Cherry Grove-тона тумана/воды/неба).",
                "&aВ отличие от ванильной Вишнёвой рощи — тут СПАВНЯТСЯ",
                "&aкролики (и сразу же заселяется колония Зайцекролов).");
        inv.setItem(22, btn(Material.ARROW, "&7&lНазад"));
        player.openInventory(inv);
    }

    private void fx(Inventory inv, int slot, Material icon, String name, String... lore) {
        inv.setItem(slot, btn(icon, name, lore));
    }

    @EventHandler(ignoreCancelled = false)
    public void onIslandsClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof IslandsHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        switch (event.getRawSlot()) {
            case 22 -> {
                player.closeInventory();
                Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("gaid"));
                return;
            }
            case 11 -> sculkIslandSmall(player);
            case 12 -> sculkIslandMedium(player);
            case 13 -> sculkIslandLarge(player);
            case 14 -> sculkCitadel(player);
            case 15 -> zaykrolGrove(player);
            default -> { return; }
        }
        // остров растёт — меню остаётся открытым (переоткрываем, чтобы сбросить курсор/слот)
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) openIslands(player);
        });
    }

    @EventHandler(ignoreCancelled = false)
    public void onCategoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CategoryHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        switch (event.getRawSlot()) {
            case 4 -> {
                player.closeInventory();
                Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("gaid"));
            }
            case 10 -> openCategory(player, Element.FIRE);
            case 11 -> openCategory(player, Element.WATER);
            case 12 -> openCategory(player, Element.WIND);
            case 13 -> openCategory(player, Element.EARTH);
            case 14 -> openCategory(player, Element.DARK);
            case 15 -> openCategory(player, Element.LIGHT);
            case 20 -> openCategory(player, null);
            case 22 -> openToggles(player);
            case 24 -> openTrailTargets(player);
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled = false)
    public void onTogglesClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TogglesHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        switch (event.getRawSlot()) {
            case 4 -> {
                player.closeInventory();
                Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("gaid"));
                return;
            }
            case 10 -> plugin.skyEffects().setEyesEnabled(!plugin.skyEffects().eyesEnabled()); // 9 глаз: вкл/выкл
            case 11 -> plugin.skyEffects().setRedEnabled(!plugin.skyEffects().redEnabled()); // красное небо: вкл/выкл
            case 12 -> plugin.demonWatcher().summonManual(player); // демон: ручной призыв (заглушка)
            case 13 -> { // демон: вкл/выкл
                boolean now = !plugin.getConfig().getBoolean("demon.enabled", true);
                plugin.getConfig().set("demon.enabled", now);
                plugin.saveConfig();
            }
            case 14 -> { // демон: цикл интервала 5/10/15/20/30/60 мин
                int cur = plugin.getConfig().getInt("demon.interval-minutes", 10);
                int nxt = me.darkz70.quirks.task.DemonWatcherTask.nextInterval(cur);
                plugin.getConfig().set("demon.interval-minutes", nxt);
                plugin.saveConfig();
            }
            case 15 -> plugin.sleepLock().setSleepDisabled(!plugin.sleepLock().sleepDisabled()); // можно спать: вкл/выкл
            case 19 -> { // трейлы: цикл частоты (тиков между спавнами)
                int cur = plugin.getConfig().getInt("particle-trails.interval-ticks", 6);
                int nxt = nextTrailInterval(cur);
                plugin.getConfig().set("particle-trails.interval-ticks", nxt);
                plugin.saveConfig();
            }
            case 20 -> { // трейлы: цикл количества частиц за раз
                int cur = plugin.getConfig().getInt("particle-trails.count", 3);
                int nxt = nextTrailCount(cur);
                plugin.getConfig().set("particle-trails.count", nxt);
                plugin.saveConfig();
            }
            default -> { return; }
        }
        // переключатель применён — меню остаётся открытым (переоткрываем, чтобы сбросить курсор/слот)
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) openToggles(player);
        });
    }

    @EventHandler(ignoreCancelled = false)
    public void onEffectsClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof EffectsHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot == 49) {
            open(player);
            return;
        }
        if (slot == 45 && holder.page > 0) {
            openCategoryPage(player, holder.category, holder.page - 1);
            return;
        }
        if (slot == 53 && holder.page < holder.pages - 1) {
            openCategoryPage(player, holder.category, holder.page + 1);
            return;
        }
        int index = holder.page * FX_PER_PAGE + slot;
        if (slot < 0 || slot >= FX_PER_PAGE || index >= holder.entries.size()) return;
        FxEntry entry = holder.entries.get(index);
        entry.action().accept(player);
        // эффект запущен — страница остаётся открытой (переоткрываем, чтобы сбросить курсор/слот)
        int page = holder.page;
        Element category = holder.category;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) openCategoryPage(player, category, page);
        });
    }


    // ---------- сводный список эффектов (легаси + новые комбо-эффекты) ----------

    private List<FxEntry> allEntries() {
        List<FxEntry> list = new ArrayList<>(legacyEntries());
        list.addAll(comboEntries());
        return list;
    }

    private FxEntry entry(Material icon, String name, List<String> lore, Set<Element> elements, Consumer<Player> action) {
        return new FxEntry(icon, name, lore, elements, action);
    }

    /** 27 уже существовавших сценических эффектов, размеченных стихиями (могут принадлежать нескольким). */
    private List<FxEntry> legacyEntries() {
        List<FxEntry> list = new ArrayList<>();
        list.add(entry(Material.MAGMA_BLOCK, "&c&lАдские разломы", List.of(
                "&7Магма-подложка, 4 трещины растут по 9 блоков с искрами,",
                "&7дымом и потрескиванием; бульканье магмы, тряска 60 блоков."),
                EnumSet.of(Element.FIRE), p -> hellRift(p)));
        list.add(entry(Material.DEEPSLATE_TILES, "&4&lБольшой разлом (с метеоритами)", List.of(
                "&7То же, но ×5: круглая/многоугольная подложка, 10 трещин,",
                "&7в небе видно падающие метеориты — кратеры на их концах",
                "&7и под эпицентром, тряска 300 блоков."),
                EnumSet.of(Element.FIRE, Element.EARTH), p -> hellRift(p, 5.0, 10, true)));
        list.add(entry(Material.BLACKSTONE, "&4&lБольшой разлом (без метеоритов)", List.of(
                "&7То же самое ×5: круглая/многоугольная подложка, 10 трещин,",
                "&7растут и дышат жаром, но без падающих метеоритов и кратеров —",
                "&7земля трескается, но не взрывается. Тряска 300 блоков."),
                EnumSet.of(Element.FIRE, Element.EARTH), p -> hellRift(p, 5.0, 10, false)));
        list.add(entry(Material.END_PORTAL_FRAME, "&4&lОткрытие ада", List.of(
                "&7Тряска 12 сек, молнии, скачки дня/ночи, затем вертикальный",
                "&7круг магмы с окантовкой ад-микса и порталом + кратер."),
                EnumSet.of(Element.FIRE, Element.DARK), p -> openHell(p)));
        list.add(entry(Material.ENDER_PEARL, "&5&lПортальный гул", List.of(
                "&7Гул стыков миров во все 120 блоков,",
                "&7столб портальных частиц 15 блоков вверх."),
                EnumSet.of(Element.DARK), p -> portalHum(p)));
        list.add(entry(Material.LAVA_BUCKET, "&6&lЛавовый гейзер", List.of(
                "&7Столб раскалённых брызг на 25 блоков вверх,",
                "&7остаётся обожжённое кольцо магмы вокруг."),
                EnumSet.of(Element.FIRE), p -> lavaGeyser(p)));
        list.add(entry(Material.CRIMSON_FUNGUS, "&c&lАдский сад", List.of(
                "&7Нейлиевая площадка (криммзон/ворп — наугад) с грибными",
                "&7«деревьями» и светящимися грибами растёт &lНАВСЕГДА&7 на",
                "&7твоём месте (как скалк-остров), затем из портальной",
                "&7дымки появляется горстка адских тварей-охранителей."),
                EnumSet.of(Element.FIRE), p -> hellGarden(p)));
        list.add(entry(Material.MAGMA_CREAM, "&c&lДвойной разлом", List.of(
                "&7Две анимированные трещины врозь под ±30°, по 14 блоков,",
                "&7каждый шов трещит и искрит."),
                EnumSet.of(Element.FIRE, Element.EARTH), p -> doubleRift(p)));
        list.add(entry(Material.ECHO_SHARD, "&3&lКолодец пустоты", List.of(
                "&7Вертикальный провал-крест глубиной 6 блоков с окантовкой",
                "&7плачущим обсидианом и лучом END-частиц вверх."),
                EnumSet.of(Element.DARK), p -> voidWell(p)));
        list.add(entry(Material.PRISMARINE_SHARD, "&9&lСтолб разлома", List.of(
                "&7Вертикальный шов магмы/чернокамня вверх на 8 блоков —",
                "&7мир трещит в небо, слышно по шагу."),
                EnumSet.of(Element.FIRE, Element.EARTH), p -> phaseScar(p)));
        list.add(entry(Material.SOUL_TORCH, "&5&lВарп-искажение", List.of(
                "&7Все в 30 блоках плывут (тошнота 5 с), кольца портальной",
                "&7карусели частиц вокруг эпицентра."),
                EnumSet.of(Element.DARK), p -> warpDistortion(p)));
        list.add(entry(Material.WITHER_ROSE, "&8&lЦунами тьмы", List.of(
                "&8Тьма накрывает 50 блоков на 8 секунд,",
                "&7тройной вал душ скалка по земле."),
                EnumSet.of(Element.DARK), p -> darknessTsunami(p)));
        list.add(entry(Material.LIGHTNING_ROD, "&e&lГром и молния", List.of(
                "&7Первый удар — настоящая молния рядом с тобой МГНОВЕННО,",
                "&7дальше 3 удара по кругу, 14 молний с магмой/чернокамнем/огнём,",
                "&73 мини-кратера, тряска вокруг. У тебя огнестойкость на 4 с."),
                EnumSet.of(Element.WIND), p -> thunder(p)));
        list.add(entry(Material.BLAZE_ROD, "&6&lМолния в небо", List.of(
                "&7Обратный разряд: белый столб END-частиц уходит вверх,",
                "&7вспышка и сухой щелчок грома."),
                EnumSet.of(Element.WIND, Element.LIGHT), p -> skyBolt(p)));
        list.add(entry(Material.SOUL_LANTERN, "&b&lСтрах", List.of(
                "&7Тьма в 60 блоках, шквал вардена, скрипка от игрока.",
                "&74 волны душ скалка на каждого, шаги под ногами."),
                EnumSet.of(Element.DARK), p -> fear(p, 60)));
        list.add(entry(Material.DRAGON_HEAD, "&5&lГлобальный страх", List.of(
                "&7То же, но на 300 блоков."),
                EnumSet.of(Element.DARK), p -> fear(p, 300)));
        list.add(entry(Material.SCULK_SHRIEKER, "&5&lПульс пустоты", List.of(
                "&7Кольцо SCULK-заряда расходится по земле,",
                "&7соник-бум вардена слышен в 60 блоках."),
                EnumSet.of(Element.DARK), p -> voidPulse(p)));
        list.add(entry(Material.NETHERITE_SCRAP, "&e&lШторм молний", List.of(
                "&7То же самое, что «Гром и молния», но &lв 5 РАЗ&7 больше",
                "&7ударов и кратеров, вдвое шире площадь и слышимость."),
                EnumSet.of(Element.WIND), p -> lightningStorm5x(p)));
        list.add(entry(Material.NAME_TAG, "&5&lНебесное послание", List.of(
                "&7Гигантская фраза из вечно скачущих рун жителей высоко",
                "&7в небе + подпись обычным текстом ниже, видно всем рядом.",
                "&7Задать текст: &f/gaid phrase <текст>"),
                EnumSet.of(Element.LIGHT), p -> skyPhrase(p, null)));
        list.add(entry(Material.GUNPOWDER, "&7&lПепельная буря", List.of(
                "&710 секунд идёт пепел в 25 блоках — как после пожара миров."),
                EnumSet.of(Element.FIRE, Element.WIND), p -> ashStorm(p)));
        list.add(entry(Material.GHAST_TEAR, "&f&lПорыв гаста", List.of(
                "&7Крик гаста у всех в 60 блоках, огненный след по кругу,",
                "&7один хлопок взрыва сверху."),
                EnumSet.of(Element.FIRE, Element.WIND), p -> ghastBurst(p)));
        list.add(entry(Material.BLAZE_POWDER, "&6&lОгненный купол", List.of(
                "&7Полусфера пламени-душ радиусом 4 вокруг точки,",
                "&58 секунд дышит (только частицы, без блоков)."),
                EnumSet.of(Element.FIRE), p -> fireDome(p)));
        list.add(entry(Material.WHITE_DYE, "&f&lДымовая завеса", List.of(
                "&7Столб дыма высотой 12 на 10 секунд — тонкий,",
                "&7плотный, виден издалека."),
                EnumSet.of(Element.WIND, Element.DARK), p -> smokeVeil(p)));
        list.add(entry(Material.FIREWORK_STAR, "&e&lИскровой ливень", List.of(
                "&78 секунд с неба сыплются искры пламени в 15 блоках."),
                EnumSet.of(Element.FIRE, Element.LIGHT), p -> sparkRain(p)));
        list.add(entry(Material.FLINT_AND_STEEL, "&6&lОгненное кольцо", List.of(
                "&7Три расширяющихся кольца пламени по земле,",
                "&7свист огня на каждой волне."),
                EnumSet.of(Element.FIRE), p -> fireRing(p)));
        list.add(entry(Material.REDSTONE, "&c&lКровавый дождь", List.of(
                "&78 секунд тёплых капель лавы с неба в 15 блоках."),
                EnumSet.of(Element.FIRE, Element.DARK), p -> lavaRain(p)));
        list.add(entry(Material.GRAVEL, "&8&lЗемлетрясение", List.of(
                "&7Шесть ударов тряски экрана подряд, грохот гравия",
                "&7ходит волнами кругом 40 блоков."),
                EnumSet.of(Element.EARTH), p -> quake(p)));
        list.add(entry(Material.ENDER_EYE, "&a&lХор эндерменов", List.of(
                "&7Шесть телепортов-хора по кругу вокруг точки,",
                "&7фиолетовые шлейфы между ними."),
                EnumSet.of(Element.DARK), p -> enderChoir(p)));
        list.add(entry(Material.FIRE_CHARGE, "&4&lВспышка-разряд", List.of(
                "&7Мгновенная вспышка неба, глухой удар грома,",
                "&7магма-пыль расходится от твоих ног."),
                EnumSet.of(Element.WIND, Element.FIRE), p -> flashDischarge(p)));
        return list;
    }

    // =====================================================================
    //  НОВЫЕ КОМБО-ЭФФЕКТЫ: по 10 штук на каждую стихию (всего 60).
    //  Каждый — комбинация узора частиц + 1-2 эффектов на игроков рядом
    //  (в радиусе действия) + 1-2 звуков. Узор и состав генерируются
    //  общим движком playCombo()/patternPoints() по описанию ComboSpec.
    // =====================================================================

    private enum FxPattern { RING, SPHERE, COLUMN, SPIRAL, RAIN, AURA, ORBIT, BURST, WAVE, CROSS }

    private record ComboSpec(Element element, Material icon, String name,
            Particle particle, @Nullable Color color, float dustSize,
            int count, double radius, FxPattern pattern, double effectRadius,
            Sound sound1, @Nullable Sound sound2, List<PotionEffect> potions) {
    }

    private List<FxEntry> comboEntries() {
        List<FxEntry> list = new ArrayList<>();
        for (ComboSpec spec : comboSpecs()) {
            list.add(entry(spec.icon(), "&f&l" + spec.name(), comboLore(spec),
                    EnumSet.of(spec.element()), p -> playCombo(p, spec)));
        }
        return list;
    }

    private List<String> comboLore(ComboSpec spec) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Стихия: &f" + spec.element().display());
        lore.add("&7Частицы вокруг тебя + эффекты/звук на игроков");
        lore.add("&7в радиусе &f" + (int) spec.effectRadius() + " &7блоков.");
        return lore;
    }

    private ComboSpec combo(Element element, Material icon, String name,
            Particle particle, @Nullable Color color, float dustSize,
            int count, double radius, FxPattern pattern, double effectRadius,
            Sound sound1, @Nullable Sound sound2, PotionEffect... potions) {
        return new ComboSpec(element, icon, name, particle, color, dustSize, count, radius,
                pattern, effectRadius, sound1, sound2, List.of(potions));
    }

    private List<ComboSpec> comboSpecs() {
        List<ComboSpec> list = new ArrayList<>();
        // ---------- ОГОНЬ (10) ----------
        list.add(combo(Element.FIRE, Material.BLAZE_POWDER, "Огненная аура",
                Particle.FLAME, null, 0, 24, 0, FxPattern.AURA, 10,
                Sound.ENTITY_BLAZE_AMBIENT, Sound.BLOCK_FIRE_AMBIENT,
                new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0, true, true)));
        list.add(combo(Element.FIRE, Material.MAGMA_CREAM, "Лавовое кольцо",
                Particle.LAVA, null, 0, 30, 3.5, FxPattern.RING, 12,
                Sound.BLOCK_LAVA_POP, Sound.BLOCK_LAVA_AMBIENT,
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 1, true, true)));
        list.add(combo(Element.FIRE, Material.FIRE_CHARGE, "Огненный столб",
                Particle.FLAME, null, 0, 40, 3, FxPattern.SPIRAL, 10,
                Sound.ENTITY_BLAZE_SHOOT, Sound.BLOCK_FIRE_AMBIENT,
                new PotionEffect(PotionEffectType.STRENGTH, 200, 0, true, true)));
        list.add(combo(Element.FIRE, Material.CAMPFIRE, "Пепельный ливень",
                Particle.LARGE_SMOKE, null, 0, 35, 6, FxPattern.RAIN, 14,
                Sound.ITEM_FIRECHARGE_USE, Sound.BLOCK_FIRE_AMBIENT,
                new PotionEffect(PotionEffectType.NAUSEA, 100, 0, true, true)));
        list.add(combo(Element.FIRE, Material.BLAZE_ROD, "Магма-шар",
                Particle.DUST, Color.fromRGB(255, 110, 0), 2.4f, 50, 2.5, FxPattern.SPHERE, 10,
                Sound.ENTITY_GHAST_SHOOT, Sound.BLOCK_LAVA_AMBIENT,
                new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0, true, true),
                new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true)));
        list.add(combo(Element.FIRE, Material.MAGMA_BLOCK, "Огненная колонна",
                Particle.FLAME, null, 0, 20, 6, FxPattern.COLUMN, 8,
                Sound.ENTITY_BLAZE_BURN, Sound.ENTITY_GHAST_WARN,
                new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 1, true, true)));
        list.add(combo(Element.FIRE, Material.TORCH, "Орбита угольков",
                Particle.LAVA, null, 0, 16, 2, FxPattern.ORBIT, 10,
                Sound.BLOCK_LAVA_POP, Sound.ENTITY_BLAZE_AMBIENT,
                new PotionEffect(PotionEffectType.GLOWING, 200, 0, true, true),
                new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0, true, true)));
        list.add(combo(Element.FIRE, Material.LAVA_BUCKET, "Вулканический всплеск",
                Particle.EXPLOSION_EMITTER, null, 0, 6, 0, FxPattern.BURST, 12,
                Sound.ENTITY_GENERIC_EXPLODE, Sound.BLOCK_FIRE_AMBIENT,
                new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true),
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 0, true, true)));
        list.add(combo(Element.FIRE, Material.NETHER_STAR, "Волна пекла",
                Particle.FLAME, null, 0, 24, 0, FxPattern.WAVE, 10,
                Sound.ENTITY_BLAZE_SHOOT, Sound.ENTITY_GHAST_WARN,
                new PotionEffect(PotionEffectType.STRENGTH, 150, 0, true, true),
                new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 150, 0, true, true)));
        list.add(combo(Element.FIRE, Material.TORCH, "Клеймо пламени",
                Particle.SOUL_FIRE_FLAME, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_FIRE_AMBIENT, Sound.ENTITY_BLAZE_AMBIENT,
                new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.GLOWING, 150, 0, true, true)));
        // ---------- ВОДА (10) ----------
        list.add(combo(Element.WATER, Material.PRISMARINE_CRYSTALS, "Водяной кокон",
                Particle.DRIPPING_WATER, null, 0, 24, 0, FxPattern.AURA, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_PLAYER_SPLASH,
                new PotionEffect(PotionEffectType.WATER_BREATHING, 400, 0, true, true)));
        list.add(combo(Element.WATER, Material.HEART_OF_THE_SEA, "Кольцо прибоя",
                Particle.SPLASH, null, 0, 30, 4, FxPattern.RING, 12,
                Sound.ENTITY_PLAYER_SPLASH, Sound.BLOCK_WATER_AMBIENT,
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 1, true, true)));
        list.add(combo(Element.WATER, Material.TRIDENT, "Водоворот",
                Particle.DRIPPING_WATER, null, 0, 36, 3, FxPattern.SPIRAL, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_GUARDIAN_ATTACK,
                new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 200, 0, true, true)));
        list.add(combo(Element.WATER, Material.KELP, "Ливень",
                Particle.FALLING_WATER, null, 0, 40, 6, FxPattern.RAIN, 14,
                Sound.ENTITY_PLAYER_SPLASH, Sound.BLOCK_WATER_AMBIENT,
                new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, true, true)));
        list.add(combo(Element.WATER, Material.NAUTILUS_SHELL, "Пузырьковый купол",
                Particle.DOLPHIN, null, 0, 45, 2.5, FxPattern.SPHERE, 10,
                Sound.ENTITY_GUARDIAN_ATTACK, Sound.BLOCK_WATER_AMBIENT,
                new PotionEffect(PotionEffectType.CONDUIT_POWER, 200, 0, true, true)));
        list.add(combo(Element.WATER, Material.ICE, "Столб прилива",
                Particle.FALLING_WATER, null, 0, 18, 6, FxPattern.COLUMN, 8,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_PLAYER_SPLASH,
                new PotionEffect(PotionEffectType.SLOW_FALLING, 80, 0, true, true),
                new PotionEffect(PotionEffectType.LEVITATION, 40, 0, true, true)));
        list.add(combo(Element.WATER, Material.BLUE_ICE, "Жемчужная орбита",
                Particle.DRIPPING_DRIPSTONE_WATER, null, 0, 16, 2, FxPattern.ORBIT, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_GUARDIAN_ATTACK,
                new PotionEffect(PotionEffectType.WATER_BREATHING, 200, 0, true, true),
                new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 200, 0, true, true)));
        list.add(combo(Element.WATER, Material.SEAGRASS, "Гейзер всплеска",
                Particle.SPLASH, null, 0, 20, 0, FxPattern.BURST, 10,
                Sound.ENTITY_PLAYER_SPLASH, Sound.BLOCK_WATER_AMBIENT,
                new PotionEffect(PotionEffectType.SLOWNESS, 60, 0, true, true),
                new PotionEffect(PotionEffectType.WATER_BREATHING, 200, 0, true, true)));
        list.add(combo(Element.WATER, Material.PRISMARINE_SHARD, "Волна прибоя",
                Particle.FALLING_WATER, null, 0, 24, 0, FxPattern.WAVE, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_GUARDIAN_ATTACK,
                new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.SLOW_FALLING, 150, 0, true, true)));
        list.add(combo(Element.WATER, Material.CONDUIT, "Печать глубин",
                Particle.DRIPPING_WATER, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_PLAYER_SPLASH,
                new PotionEffect(PotionEffectType.WATER_BREATHING, 200, 0, true, true),
                new PotionEffect(PotionEffectType.CONDUIT_POWER, 200, 0, true, true)));
        // ---------- ВЕТЕР / ГРОЗА (10) ----------
        list.add(combo(Element.WIND, Material.PHANTOM_MEMBRANE, "Ветряной плащ",
                Particle.CLOUD, null, 0, 24, 0, FxPattern.AURA, 10,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ENTITY_ENDER_DRAGON_FLAP,
                new PotionEffect(PotionEffectType.SPEED, 200, 1, true, true)));
        list.add(combo(Element.WIND, Material.FEATHER, "Кольцо смерча",
                Particle.CLOUD, null, 0, 32, 4, FxPattern.RING, 12,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ITEM_ELYTRA_FLYING,
                new PotionEffect(PotionEffectType.SLOWNESS, 80, 1, true, true)));
        list.add(combo(Element.WIND, Material.ELYTRA, "Вихрь",
                Particle.SWEEP_ATTACK, null, 0, 30, 3, FxPattern.SPIRAL, 10,
                Sound.ITEM_ELYTRA_FLYING, Sound.ENTITY_ENDER_DRAGON_FLAP,
                new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 2, true, true)));
        list.add(combo(Element.WIND, Material.STRING, "Шквал",
                Particle.CLOUD, null, 0, 40, 7, FxPattern.RAIN, 14,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ENTITY_GHAST_WARN,
                new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, true, true)));
        list.add(combo(Element.WIND, Material.WHITE_WOOL, "Грозовой шар",
                Particle.WHITE_SMOKE, null, 0, 45, 2.5, FxPattern.SPHERE, 10,
                Sound.ENTITY_ENDER_DRAGON_FLAP, Sound.ITEM_ELYTRA_FLYING,
                new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, true, true)));
        list.add(combo(Element.WIND, Material.GHAST_TEAR, "Торнадо",
                Particle.CLOUD, null, 0, 20, 7, FxPattern.COLUMN, 8,
                Sound.ITEM_ELYTRA_FLYING, Sound.ENTITY_LIGHTNING_BOLT_THUNDER,
                new PotionEffect(PotionEffectType.LEVITATION, 40, 0, true, true),
                new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 1, true, true)));
        list.add(combo(Element.WIND, Material.FIREWORK_ROCKET, "Электрический вихрь",
                Particle.FLASH, null, 0, 12, 2.5, FxPattern.ORBIT, 10,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ENTITY_ENDER_DRAGON_GROWL,
                new PotionEffect(PotionEffectType.GLOWING, 150, 0, true, true),
                new PotionEffect(PotionEffectType.SPEED, 150, 0, true, true)));
        list.add(combo(Element.WIND, Material.SNOWBALL, "Громовой удар",
                Particle.FLASH, null, 0, 10, 0, FxPattern.BURST, 12,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ENTITY_ENDER_DRAGON_GROWL,
                new PotionEffect(PotionEffectType.WEAKNESS, 80, 0, true, true),
                new PotionEffect(PotionEffectType.SLOWNESS, 80, 0, true, true)));
        list.add(combo(Element.WIND, Material.GLASS_PANE, "Порыв",
                Particle.SWEEP_ATTACK, null, 0, 20, 0, FxPattern.WAVE, 10,
                Sound.ITEM_ELYTRA_FLYING, Sound.ENTITY_PLAYER_ATTACK_SWEEP,
                new PotionEffect(PotionEffectType.SPEED, 150, 0, true, true),
                new PotionEffect(PotionEffectType.JUMP_BOOST, 150, 0, true, true)));
        list.add(combo(Element.WIND, Material.PAPER, "Клеймо бури",
                Particle.CLOUD, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ITEM_ELYTRA_FLYING,
                new PotionEffect(PotionEffectType.SLOW_FALLING, 150, 0, true, true),
                new PotionEffect(PotionEffectType.SPEED, 150, 0, true, true)));
        // ---------- ЗЕМЛЯ (10) ----------
        list.add(combo(Element.EARTH, Material.COBBLED_DEEPSLATE, "Каменная аура",
                Particle.DUST, Color.fromRGB(120, 120, 120), 2.0f, 24, 0, FxPattern.AURA, 10,
                Sound.BLOCK_STONE_BREAK, Sound.BLOCK_GRAVEL_STEP,
                new PotionEffect(PotionEffectType.RESISTANCE, 200, 1, true, true)));
        list.add(combo(Element.EARTH, Material.STONE, "Каменное кольцо",
                Particle.CRIT, null, 0, 30, 4, FxPattern.RING, 12,
                Sound.BLOCK_GRAVEL_BREAK, Sound.BLOCK_STONE_BREAK,
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 1, true, true)));
        list.add(combo(Element.EARTH, Material.DIRT, "Земляной столб",
                Particle.DUST, Color.fromRGB(110, 80, 40), 2.0f, 36, 3, FxPattern.SPIRAL, 10,
                Sound.BLOCK_GRAVEL_STEP, Sound.BLOCK_STONE_BREAK,
                new PotionEffect(PotionEffectType.STRENGTH, 200, 1, true, true)));
        list.add(combo(Element.EARTH, Material.GRAVEL, "Каменный дождь",
                Particle.CRIT, null, 0, 40, 6, FxPattern.RAIN, 14,
                Sound.BLOCK_GRAVEL_BREAK, Sound.BLOCK_STONE_BREAK,
                new PotionEffect(PotionEffectType.MINING_FATIGUE, 80, 0, true, true)));
        list.add(combo(Element.EARTH, Material.CLAY_BALL, "Каменный купол",
                Particle.DUST, Color.fromRGB(150, 150, 150), 2.2f, 45, 2.5, FxPattern.SPHERE, 10,
                Sound.BLOCK_STONE_BREAK, Sound.BLOCK_BASALT_BREAK,
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.SLOWNESS, 80, 0, true, true)));
        list.add(combo(Element.EARTH, Material.DEEPSLATE, "Скальный столб",
                Particle.CRIT, null, 0, 20, 6, FxPattern.COLUMN, 8,
                Sound.BLOCK_BASALT_BREAK, Sound.BLOCK_STONE_BREAK,
                new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 1, true, true)));
        list.add(combo(Element.EARTH, Material.MOSS_BLOCK, "Орбита осколков",
                Particle.MYCELIUM, null, 0, 16, 2, FxPattern.ORBIT, 10,
                Sound.BLOCK_GRAVEL_STEP, Sound.ENTITY_IRON_GOLEM_ATTACK,
                new PotionEffect(PotionEffectType.HASTE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true)));
        list.add(combo(Element.EARTH, Material.FLINT, "Подземный толчок",
                Particle.COMPOSTER, null, 0, 20, 0, FxPattern.BURST, 12,
                Sound.ENTITY_IRON_GOLEM_ATTACK, Sound.BLOCK_STONE_BREAK,
                new PotionEffect(PotionEffectType.SLOWNESS, 80, 0, true, true),
                new PotionEffect(PotionEffectType.WEAKNESS, 80, 0, true, true)));
        list.add(combo(Element.EARTH, Material.BRICK, "Волна камня",
                Particle.DUST, Color.fromRGB(100, 70, 50), 2.0f, 24, 0, FxPattern.WAVE, 10,
                Sound.BLOCK_GRAVEL_STEP, Sound.BLOCK_BASALT_BREAK,
                new PotionEffect(PotionEffectType.STRENGTH, 150, 0, true, true),
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true)));
        list.add(combo(Element.EARTH, Material.ROOTED_DIRT, "Печать недр",
                Particle.CRIT, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_STONE_BREAK, Sound.ENTITY_IRON_GOLEM_REPAIR,
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.HASTE, 150, 0, true, true)));
        // ---------- ТЬМА (10) ----------
        list.add(combo(Element.DARK, Material.SCULK, "Покров тьмы",
                Particle.SCULK_SOUL, null, 0, 24, 0, FxPattern.AURA, 10,
                Sound.ENTITY_WARDEN_HEARTBEAT, Sound.ENTITY_WARDEN_LISTENING_ANGRY,
                new PotionEffect(PotionEffectType.DARKNESS, 150, 0, true, true)));
        list.add(combo(Element.DARK, Material.SCULK_SENSOR, "Кольцо бездны",
                Particle.SOUL, null, 0, 30, 4, FxPattern.RING, 12,
                Sound.ENTITY_WARDEN_SNIFF, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK,
                new PotionEffect(PotionEffectType.BLINDNESS, 100, 0, true, true)));
        list.add(combo(Element.DARK, Material.ECHO_SHARD, "Искажение",
                Particle.PORTAL, null, 0, 40, 3, FxPattern.SPIRAL, 10,
                Sound.BLOCK_PORTAL_AMBIENT, Sound.ENTITY_ENDERMAN_TELEPORT,
                new PotionEffect(PotionEffectType.NAUSEA, 120, 0, true, true)));
        list.add(combo(Element.DARK, Material.WITHER_ROSE, "Чернильный ливень",
                Particle.SQUID_INK, null, 0, 35, 6, FxPattern.RAIN, 14,
                Sound.ENTITY_WITHER_AMBIENT, Sound.PARTICLE_SOUL_ESCAPE,
                new PotionEffect(PotionEffectType.WEAKNESS, 150, 1, true, true)));
        list.add(combo(Element.DARK, Material.SOUL_SAND, "Мрачный купол",
                Particle.WITCH, null, 0, 45, 2.5, FxPattern.SPHERE, 10,
                Sound.ENTITY_WARDEN_ROAR, Sound.BLOCK_SCULK_CATALYST_BLOOM,
                new PotionEffect(PotionEffectType.INVISIBILITY, 80, 0, true, true)));
        list.add(combo(Element.DARK, Material.CRYING_OBSIDIAN, "Разлом бездны",
                Particle.REVERSE_PORTAL, null, 0, 20, 6, FxPattern.COLUMN, 8,
                Sound.ENTITY_WITHER_SPAWN, Sound.BLOCK_PORTAL_AMBIENT,
                new PotionEffect(PotionEffectType.WITHER, 60, 0, true, true)));
        list.add(combo(Element.DARK, Material.SOUL_LANTERN, "Орбита душ",
                Particle.SOUL, null, 0, 16, 2, FxPattern.ORBIT, 10,
                Sound.PARTICLE_SOUL_ESCAPE, Sound.ENTITY_WARDEN_SNIFF,
                new PotionEffect(PotionEffectType.DARKNESS, 150, 0, true, true),
                new PotionEffect(PotionEffectType.WEAKNESS, 150, 0, true, true)));
        list.add(combo(Element.DARK, Material.SCULK_SHRIEKER, "Шёпот из бездны",
                Particle.SCULK_CHARGE_POP, null, 0, 20, 0, FxPattern.BURST, 12,
                Sound.ENTITY_WARDEN_SONIC_BOOM, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK,
                new PotionEffect(PotionEffectType.BLINDNESS, 80, 0, true, true),
                new PotionEffect(PotionEffectType.NAUSEA, 80, 0, true, true)));
        list.add(combo(Element.DARK, Material.NETHERITE_SCRAP, "Волна теней",
                Particle.SCULK_SOUL, null, 0, 24, 0, FxPattern.WAVE, 10,
                Sound.ENTITY_WARDEN_STEP, Sound.ENTITY_WARDEN_ANGRY,
                new PotionEffect(PotionEffectType.WEAKNESS, 150, 0, true, true),
                new PotionEffect(PotionEffectType.DARKNESS, 150, 0, true, true)));
        list.add(combo(Element.DARK, Material.SOUL_TORCH, "Печать тьмы",
                Particle.SOUL, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_PORTAL_AMBIENT, Sound.ENTITY_ENDERMAN_TELEPORT,
                new PotionEffect(PotionEffectType.DARKNESS, 150, 0, true, true),
                new PotionEffect(PotionEffectType.INVISIBILITY, 150, 0, true, true)));
        // ---------- СВЕТ (10) ----------
        list.add(combo(Element.LIGHT, Material.GLOWSTONE, "Нимб",
                Particle.END_ROD, null, 0, 24, 0, FxPattern.AURA, 10,
                Sound.ENTITY_PLAYER_LEVELUP, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.GLOWING, 200, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.END_ROD, "Кольцо рассвета",
                Particle.FIREWORK, null, 0, 30, 4, FxPattern.RING, 12,
                Sound.BLOCK_BEACON_ACTIVATE, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.SPEED, 150, 1, true, true)));
        list.add(combo(Element.LIGHT, Material.GLOW_BERRIES, "Восходящий свет",
                Particle.GLOW, null, 0, 36, 3, FxPattern.SPIRAL, 10,
                Sound.BLOCK_BEACON_AMBIENT, Sound.ENTITY_PLAYER_LEVELUP,
                new PotionEffect(PotionEffectType.JUMP_BOOST, 150, 1, true, true)));
        list.add(combo(Element.LIGHT, Material.FIREWORK_STAR, "Звёздный дождь",
                Particle.FIREWORK, null, 0, 40, 6, FxPattern.RAIN, 14,
                Sound.ITEM_TOTEM_USE, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.REGENERATION, 100, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.SEA_LANTERN, "Сфера благодати",
                Particle.END_ROD, null, 0, 45, 2.5, FxPattern.SPHERE, 10,
                Sound.BLOCK_BEACON_POWER_SELECT, Sound.ENTITY_PLAYER_LEVELUP,
                new PotionEffect(PotionEffectType.ABSORPTION, 200, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.BEACON, "Столб рассвета",
                Particle.GLOW, null, 0, 20, 6, FxPattern.COLUMN, 8,
                Sound.BLOCK_BEACON_AMBIENT, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.AMETHYST_SHARD, "Звёздная орбита",
                Particle.END_ROD, null, 0, 16, 2, FxPattern.ORBIT, 10,
                Sound.ITEM_TOTEM_USE, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.GLOWING, 150, 0, true, true),
                new PotionEffect(PotionEffectType.SATURATION, 20, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.TOTEM_OF_UNDYING, "Благословение",
                Particle.TOTEM_OF_UNDYING, null, 0, 12, 0, FxPattern.BURST, 12,
                Sound.ITEM_TOTEM_USE, Sound.ENTITY_PLAYER_LEVELUP,
                new PotionEffect(PotionEffectType.REGENERATION, 150, 0, true, true),
                new PotionEffect(PotionEffectType.ABSORPTION, 150, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.GLOW_INK_SAC, "Волна света",
                Particle.GLOW, null, 0, 24, 0, FxPattern.WAVE, 10,
                Sound.BLOCK_BEACON_ACTIVATE, Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                new PotionEffect(PotionEffectType.SPEED, 150, 0, true, true),
                new PotionEffect(PotionEffectType.GLOWING, 150, 0, true, true)));
        list.add(combo(Element.LIGHT, Material.SUNFLOWER, "Печать света",
                Particle.END_ROD, null, 0, 10, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_BEACON_AMBIENT, Sound.ITEM_TOTEM_USE,
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true),
                new PotionEffect(PotionEffectType.REGENERATION, 150, 0, true, true)));
        // ---------- #99: ДОПОЛНИТЕЛЬНО — снег/вода/электричество/природа/камень ----------
        // было Particle.CLOUD + цвет — CLOUD не поддерживает DustOptions, сервер
        // кидал IllegalArgumentException и кнопка визуально «не работала» (доклад Лёши):
        // «Снежный вихрь» и «Ледяная буря» — обе кнопки молча падали без эффекта.
        list.add(combo(Element.WATER, Material.POWDER_SNOW_BUCKET, "Снежный вихрь",
                Particle.DUST, Color.fromRGB(235, 245, 255), 1.6f, 36, 4, FxPattern.SPIRAL, 10,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_PLAYER_SPLASH,
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 1, true, true)));
        list.add(combo(Element.WATER, Material.SNOW_BLOCK, "Ледяная буря",
                Particle.DUST, Color.fromRGB(190, 225, 255), 2.0f, 40, 6, FxPattern.RAIN, 14,
                Sound.BLOCK_WATER_AMBIENT, Sound.ENTITY_GUARDIAN_ATTACK,
                new PotionEffect(PotionEffectType.SLOWNESS, 100, 2, true, true),
                new PotionEffect(PotionEffectType.WEAKNESS, 80, 0, true, true)));
        list.add(combo(Element.WATER, Material.TURTLE_HELMET, "Жемчужный поток",
                Particle.DRIPPING_WATER, null, 0, 30, 0, FxPattern.BURST, 10,
                Sound.ENTITY_PLAYER_SPLASH, Sound.BLOCK_WATER_AMBIENT,
                new PotionEffect(PotionEffectType.WATER_BREATHING, 300, 0, true, true),
                new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 200, 0, true, true)));
        list.add(combo(Element.WIND, Material.LIGHTNING_ROD, "Искровой разряд",
                Particle.FLASH, null, 0, 16, 3, FxPattern.SPHERE, 10,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ENTITY_ENDER_DRAGON_GROWL,
                new PotionEffect(PotionEffectType.GLOWING, 150, 0, true, true)));
        list.add(combo(Element.WIND, Material.COPPER_INGOT, "Молниевый купол",
                Particle.FLASH, null, 0, 24, 5, FxPattern.RING, 12,
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER, Sound.ITEM_ELYTRA_FLYING,
                new PotionEffect(PotionEffectType.SPEED, 120, 1, true, true),
                new PotionEffect(PotionEffectType.SLOWNESS, 60, 0, true, true)));
        list.add(combo(Element.EARTH, Material.OAK_SAPLING, "Цветение природы",
                Particle.COMPOSTER, null, 0, 32, 0, FxPattern.AURA, 10,
                Sound.ITEM_NETHER_WART_PLANT, Sound.BLOCK_GRAVEL_STEP,
                new PotionEffect(PotionEffectType.REGENERATION, 150, 0, true, true),
                new PotionEffect(PotionEffectType.HASTE, 100, 0, true, true)));
        list.add(combo(Element.EARTH, Material.MOSS_CARPET, "Лесной вихрь",
                Particle.MYCELIUM, null, 0, 28, 4, FxPattern.SPIRAL, 10,
                Sound.BLOCK_GRAVEL_STEP, Sound.ENTITY_IRON_GOLEM_REPAIR,
                new PotionEffect(PotionEffectType.JUMP_BOOST, 120, 1, true, true),
                new PotionEffect(PotionEffectType.REGENERATION, 120, 0, true, true)));
        list.add(combo(Element.EARTH, Material.GRANITE, "Гранитный удар",
                Particle.CRIT, null, 0, 24, 0, FxPattern.CROSS, 10,
                Sound.BLOCK_STONE_BREAK, Sound.BLOCK_BASALT_BREAK,
                new PotionEffect(PotionEffectType.STRENGTH, 150, 1, true, true),
                new PotionEffect(PotionEffectType.RESISTANCE, 150, 0, true, true)));
        return list;
    }

    /** Общий движок: рисует узор частиц у игрока + даёт эффекты/звуки всем рядом. */
    private void playCombo(Player admin, ComboSpec spec) {
        World world = admin.getWorld();
        Location at = admin.getLocation();
        for (Location point : patternPoints(at, spec)) {
            if (spec.color() != null) {
                world.spawnParticle(spec.particle(), point, 1, 0, 0, 0, 0,
                        new Particle.DustOptions(spec.color(), spec.dustSize()));
            } else {
                world.spawnParticle(spec.particle(), point, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }
        for (Player target : playersIn(at, spec.effectRadius())) {
            for (PotionEffect pe : spec.potions()) target.addPotionEffect(pe);
            target.playSound(at, spec.sound1(), SoundCategory.PLAYERS, 1f, 1f);
            if (spec.sound2() != null) target.playSound(at, spec.sound2(), SoundCategory.AMBIENT, 0.8f, 0.9f);
        }
    }

    private List<Location> patternPoints(Location at, ComboSpec spec) {
        List<Location> out = new ArrayList<>();
        var rnd = ThreadLocalRandom.current();
        switch (spec.pattern()) {
            case RING -> {
                for (int i = 0; i < spec.count(); i++) {
                    double a = Math.PI * 2 * i / spec.count();
                    out.add(at.clone().add(Math.cos(a) * spec.radius(), 0.15, Math.sin(a) * spec.radius()));
                }
            }
            case SPHERE -> {
                for (int i = 0; i < spec.count(); i++) {
                    double theta = rnd.nextDouble(0, Math.PI * 2);
                    double phi = rnd.nextDouble(0, Math.PI);
                    double x = spec.radius() * Math.sin(phi) * Math.cos(theta);
                    double y = spec.radius() * Math.cos(phi);
                    double z = spec.radius() * Math.sin(phi) * Math.sin(theta);
                    out.add(at.clone().add(x, 1.2 + y, z));
                }
            }
            case COLUMN -> {
                int count = Math.max(1, spec.count());
                for (int i = 0; i < count; i++) {
                    out.add(at.clone().add(0, i * (spec.radius() / count), 0));
                }
            }
            case SPIRAL -> {
                int count = Math.max(1, spec.count());
                for (int i = 0; i < count; i++) {
                    double t = i * 0.5;
                    double shrink = 1.0 - (double) i / count;
                    out.add(at.clone().add(Math.cos(t) * spec.radius() * shrink,
                            (double) i / count * spec.radius(), Math.sin(t) * spec.radius() * shrink));
                }
            }
            case RAIN -> {
                for (int i = 0; i < spec.count(); i++) {
                    out.add(at.clone().add(rnd.nextDouble(-spec.radius(), spec.radius()),
                            3 + rnd.nextDouble(0, 4), rnd.nextDouble(-spec.radius(), spec.radius())));
                }
            }
            case AURA -> {
                for (int i = 0; i < spec.count(); i++) {
                    double a = Math.PI * 2 * i / spec.count();
                    out.add(at.clone().add(Math.cos(a) * 0.7, 1 + Math.sin(a * 2) * 0.4, Math.sin(a) * 0.7));
                }
            }
            case ORBIT -> {
                for (int i = 0; i < spec.count(); i++) {
                    double a = Math.PI * 2 * i / spec.count();
                    out.add(at.clone().add(Math.cos(a) * spec.radius(), 2.2, Math.sin(a) * spec.radius()));
                }
            }
            case BURST -> {
                for (int i = 0; i < spec.count(); i++) out.add(at.clone().add(0, 1.2, 0));
            }
            case WAVE -> {
                for (int i = 0; i < spec.count(); i++) {
                    double x = (i - spec.count() / 2.0) * 0.35;
                    double y = 1.2 + Math.sin(i * 0.6) * 0.7;
                    out.add(at.clone().add(x, y, 0));
                }
            }
            case CROSS -> {
                int half = Math.max(1, spec.count()) / 2;
                for (int i = -half; i <= half; i++) {
                    out.add(at.clone().add(i * 0.4, 1.2, 0));
                    out.add(at.clone().add(0, 1.2, i * 0.4));
                }
            }
        }
        return out;
    }


    // ---------- адские разломы ----------

    private void hellRift(Player admin) {
        hellRift(admin, 1.0, 4, true);
    }

    /** Адские разломы со шкалой: scale=5 — «Большой разлом» (#99: ×2 варианта —
     *  с падающими метеоритами на концах трещин/в эпицентре, и без них). */
    private void hellRift(Player admin, double scale, int lines, boolean meteors) {
        Location at = admin.getLocation();
        World world = at.getWorld();
        if (world == null) return;
        int bx = at.getBlockX();
        int by = at.getBlockY() - 1; // грунт под ногами
        int bz = at.getBlockZ();

        // магма-подложка под админом: у «большого разлома» (scale>=2) — не квадрат,
        // а круг/многоугольник с рваным краем (#99); у обычных адских разломов форма
        // не менялась — остаётся старый квадрат.
        int pad = Math.max(1, (int) Math.round(scale * 1.4));
        boolean round = scale >= 2;
        double jitter = pad * 0.18;
        for (int dx = -pad; dx <= pad; dx++) {
            for (int dz = -pad; dz <= pad; dz++) {
                if (round) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    double edge = pad + ThreadLocalRandom.current().nextDouble(-jitter, jitter);
                    if (d > edge) continue;
                }
                Block block = world.getBlockAt(bx + dx, by, bz + dz);
                if (canTurn(block)) block.setType(Material.MAGMA_BLOCK);
            }
        }
        // огни из-под земли (три вспышки)
        for (int burst = 0; burst < 3; burst++) {
            int ticks = burst * 8;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < 24; i++) {
                    double ox = ThreadLocalRandom.current().nextDouble(-4, 4);
                    double oz = ThreadLocalRandom.current().nextDouble(-4, 4);
                    world.spawnParticle(Particle.FLAME, bx + 0.5 + ox * Math.min(3, scale),
                            by + 1.1, bz + 0.5 + oz * Math.min(3, scale),
                            (int) (4 * scale), 0.15, 0.25, 0.15, 0.01);
                }
            }, ticks);
        }
        // трещины-линии РАСТУТ от эпицентра шаг за шагом (слышно и видно продвижение)
        for (int line = 0; line < lines; line++) {
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            int len = (int) Math.round(9 * scale);
            for (int step = 1; step <= len; step++) {
                final int fs = step;
                int px = bx + (int) Math.round(Math.cos(angle) * step);
                int pz = bz + (int) Math.round(Math.sin(angle) * step);
                // каждые 2 шага трещины — свой тик (растёт в глазах)
                int ticks = line * 4 + step * 2;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    Block block = world.getBlockAt(px, by, pz);
                    if (!canTurn(block)) return;
                    block.setType(Material.MAGMA_BLOCK);
                    Location tip = new Location(world, px + 0.5, by, pz + 0.5);
                    // раскалённый шов: лава-искры + серный дым + потрескивание
                    world.spawnParticle(Particle.LAVA, px + 0.5, by + 1.2, pz + 0.5, 3, 0.2, 0.1, 0.2, 0);
                    world.spawnParticle(Particle.WHITE_SMOKE, px + 0.5, by + 1.0, pz + 0.5, 4, 0.15, 0.3, 0.15, 0.01);
                    world.spawnParticle(Particle.FLAME, px + 0.5, by + 1.3, pz + 0.5, 2, 0.15, 0.2, 0.15, 0.01);
                    world.playSound(tip, Sound.BLOCK_LAVA_POP, SoundCategory.BLOCKS, 0.9f, 0.55f + fs * 0.02f);
                    world.playSound(tip, Sound.BLOCK_BASALT_BREAK, SoundCategory.BLOCKS, 0.7f, 0.8f);
                }, ticks);
            }
            // финал линии: всплеск жара (+ метеорит и кратер при большом разломе «с метеоритами»)
            int endTicks = line * 4 + len * 2 + 4;
            double ex = bx + Math.cos(angle) * len;
            double ez = bz + Math.sin(angle) * len;
            if (meteors && scale >= 2) {
                meteorStreak(world, ex, by, ez, Math.max(0, endTicks - 10));
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.LAVA, ex, by + 1.4, ez, 20, 0.6, 0.4, 0.6, 0.02);
                world.spawnParticle(Particle.EXPLOSION, ex, by + 1.2, ez, 2, 0.1, 0.1, 0.1, 0);
                world.playSound(new Location(world, ex, by, ez),
                        Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 0.8f, 0.8f);
                if (meteors && scale >= 2) { // большой разлом «с метеоритами»: кратер на конце трещины
                    crater(world, new Location(world, (int) Math.round(ex), by, (int) Math.round(ez)),
                            (int) Math.round(2 + scale * 0.6));
                }
            }, endTicks);
        }
        // бульканье магмы над швами — три волны после завершения роста
        for (int wave = 0; wave < 3; wave++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < lines * 4; i++) {
                    double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                    double d = ThreadLocalRandom.current().nextDouble(2, 9 * scale);
                    world.playSound(new Location(world, bx + Math.cos(a) * d, by, bz + Math.sin(a) * d),
                            Sound.BLOCK_LAVA_AMBIENT, SoundCategory.BLOCKS, 0.8f, 0.7f);
                }
            }, lines * 4 + (int) (20 * wave));
        }
        if (meteors && scale >= 2) { // и воронка под эпицентром (вариант «с метеоритами»)
            meteorStreak(world, bx + 0.5, by, bz + 0.5, 15);
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    crater(world, new Location(world, bx, by - 1, bz), (int) Math.round(2 + scale * 0.8)), 30L);
        }
        // пар из-под блока админа во все стороны
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            double spread = Math.min(15, 4.0 * scale);
            world.spawnParticle(Particle.WHITE_SMOKE, bx + 0.5, by + 1.0, bz + 0.5,
                    (int) (160 * scale), spread, 0.4, spread, 0.05);
            world.playSound(at, Sound.BLOCK_FIRE_AMBIENT, SoundCategory.BLOCKS, 2f, 0.7f);
        }, 12L);
        shakeNearby(admin.getLocation(), 60 * scale, 3);
    }


    /** #99: визуальный «падающий метеорит» — огненный след с неба вниз к точке удара,
     *  запускается незадолго до взрыва/кратера, чтобы разлом буквально выглядел так,
     *  будто в это место прилетело что-то с неба (а не просто разверзлась земля). */
    private void meteorStreak(World world, double x, double groundY, double z, int delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            double startY = groundY + 22;
            int steps = 10;
            for (int i = 0; i <= steps; i++) {
                final int fi = i;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    double y = startY - (startY - groundY) * fi / steps;
                    world.spawnParticle(Particle.FLAME, x, y, z, 6, 0.12, 0.12, 0.12, 0.01);
                    world.spawnParticle(Particle.LAVA, x, y, z, 1, 0.05, 0.05, 0.05, 0);
                    world.spawnParticle(Particle.WHITE_SMOKE, x, y, z, 3, 0.1, 0.1, 0.1, 0.01);
                }, (long) i);
            }
            world.playSound(new Location(world, x, groundY, z),
                    Sound.ENTITY_GHAST_SHOOT, SoundCategory.BLOCKS, 1.2f, 0.6f);
        }, Math.max(0, delayTicks));
    }

    /** Кратер: выгрызает полусферу радиуса r вниз от center, кромка — обожжённый камень. */
    private void crater(World world, Location center, int r) {
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= 0; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz);
                    Block b = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (!canTurn(b) || b.getType() == Material.MAGMA_BLOCK) continue;
                    if (d <= r - 1.2) {
                        b.setType(Material.AIR);                 // выемка
                    } else if (d <= r + 0.4) {
                        b.setType(HELL_MIX[ThreadLocalRandom.current()
                                .nextInt(HELL_MIX.length)]);     // обожжённая кромка
                    }
                }
            }
        }
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center, 3, 0.4, 0.4, 0.4, 0);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 1.4f, 0.7f);
        // языки пламени на кромке — разлом ещё дышит
        for (int i = 0; i < r * 2; i++) {
            double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            Block edge = world.getBlockAt(cx + (int) Math.round(Math.cos(a) * r),
                    cy, cz + (int) Math.round(Math.sin(a) * r));
            Block above = edge.getRelative(0, 1, 0);
            if (above.getType().isAir() && edge.getType().isSolid()) {
                above.setType(Material.FIRE);
            }
        }
    }
    private static boolean canTurn(Block block) {
        return switch (block.getType()) {
            case AIR, BEDROCK, BARRIER, COMMAND_BLOCK, STRUCTURE_BLOCK,
                 WATER, LAVA, OBSIDIAN, MAGMA_BLOCK -> false;
            default -> block.getType().isSolid();
        };
    }

    // ---------- гром и молния ----------

    private void thunder(Player admin) {
        lightningStorm(admin, 1.0);
    }

    /** Шторм молний: ×5 ударов, ×2 площадь и слышимость «Грома и молнии». */
    private void lightningStorm5x(Player admin) {
        lightningStorm(admin, 5.0);
    }

    /**
     * Гром и молния со шкалой: scale=1 — «Гром и молния», scale=5 — «Шторм
     * молний» (в 5 раз больше ударов и кратеров, вдвое шире площадь и
     * слышимость). Первый удар — настоящая, НАСТОЯЩАЯ ванильная молния
     * {@code World#strikeLightning}, бьёт СИНХРОННО в момент клика (без
     * runTaskLater) прямо рядом с админом — гарантированный мгновенный
     * видимый и слышимый результат, не зависящий от таймингов шедулера.
     * Остальные удары (не ближе 2 блоков от самого админа, чтобы не поджигать
     * его под ногами) идут уже как безопасный эффект без урона.
     */
    private void lightningStorm(Player admin, double scale) {
        try {
            Location at = admin.getLocation();
            World world = at.getWorld();
            if (world == null) return;
            int bx = at.getBlockX();
            int by = at.getBlockY() - 1;
            int bz = at.getBlockZ();

            int centerStrikes = (int) Math.round(3 * scale);
            int randomStrikes = (int) Math.round(14 * scale);
            int craterStrikes = (int) Math.round(3 * scale);
            double radius = Math.min(60, 20 * scale);
            double soundRadius = Math.min(400, 90 * scale);

            // 0) НАСТОЯЩИЙ удар молнии СИНХРОННО, в 2 блоках от админа (не точно
            // под ногами — чтобы не поджечь его самого) — гарантированный мгновенный
            // видимый+слышимый отклик на клик, без зависимости от шедулера/тиков.
            double a0 = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            Location firstStrike = at.clone().add(Math.cos(a0) * 2.2, 0, Math.sin(a0) * 2.2);
            world.strikeLightning(firstStrike);
            world.spawnParticle(Particle.FLASH, at.clone().add(0, 2, 0), 1, 0, 0, 0, 0);
            for (Player nearby : playersIn(at, soundRadius)) {
                nearby.playSound(at, Sound.ENTITY_WITHER_SPAWN, SoundCategory.WEATHER, 0.5f, 0.5f);
                if (scale > 1) {
                    nearby.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.WEATHER, 0.4f, 0.4f);
                }
            }
            // даём админу 4 сек огнестойкости — его собственный эффект не должен
            // поджечь/ослепить (экран краснеет от огня) его самого
            admin.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 80, 0, true, false, false));

            // центральные удары по кольцу ВОКРУГ админа (не точно под ногами) — с растущей силой звука
            for (int i = 0; i < centerStrikes; i++) {
                final float pitch = 0.7f + (i % 5) * 0.1f;
                final int fi = i;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    double ang = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                    double dist = 2.0 + fi * 0.6;
                    Location strike = at.clone().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist);
                    strike.setY(world.getHighestBlockYAt(strike) + 1.0);
                    world.strikeLightningEffect(strike);
                    lightningParticles(world, strike);
                    for (Player nearby : playersIn(at, soundRadius)) {
                        nearby.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER,
                                SoundCategory.WEATHER, 3f, pitch);
                    }
                }, 6L + i * 8L);
            }
            // оплавленное кольцо земли ВОКРУГ эпицентра (радиус 2-4) — не под ногами самого админа
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d < 2.0 || d > 4.0) continue;
                    Block block = world.getBlockAt(bx + dx, by, bz + dz);
                    if (canTurn(block)) block.setType(Material.MAGMA_BLOCK);
                }
            }

            // удары по случайным точкам вокруг, вразнобой
            for (int i = 0; i < randomStrikes; i++) {
                int ticks = 20 + i * 3 + ThreadLocalRandom.current().nextInt(0, 3);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                    double r = ThreadLocalRandom.current().nextDouble(3, radius);
                    int px = bx + (int) Math.round(Math.cos(a) * r);
                    int pz = bz + (int) Math.round(Math.sin(a) * r);
                    int py = world.getHighestBlockYAt(px, pz) + 1;
                    Location strike = new Location(world, px + 0.5, py, pz + 0.5);
                    world.strikeLightningEffect(strike);
                    Block floor = world.getBlockAt(px, py - 1, pz);
                    if (canTurn(floor)) {
                        floor.setType(ThreadLocalRandom.current().nextInt(3) == 0
                                ? Material.BLACKSTONE : Material.MAGMA_BLOCK);
                        Block flame = floor.getRelative(0, 1, 0);
                        if (flame.getType().isAir()
                                && ThreadLocalRandom.current().nextBoolean()) flame.setType(Material.FIRE);
                    }
                    lightningParticles(world, strike);
                    thunderSounds(strike, soundRadius);
                }, ticks);
            }
            // «входящие» удары выбивают маленькие кратеры
            for (int i = 0; i < craterStrikes; i++) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                    double r = ThreadLocalRandom.current().nextDouble(6, Math.max(7, radius * 0.8));
                    int px = bx + (int) Math.round(Math.cos(a) * r);
                    int pz = bz + (int) Math.round(Math.sin(a) * r);
                    int py = world.getHighestBlockYAt(px, pz);
                    world.strikeLightningEffect(new Location(world, px + 0.5, py + 1, pz + 0.5));
                    crater(world, new Location(world, px, py, pz), 2);
                }, 40L + i * 8L);
            }
            shakeNearby(at, soundRadius, (int) Math.round(4 * Math.min(3, scale)));
        } catch (Exception ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Эффект «Гром и молния»/«Шторм молний» упал с исключением", ex);
        }
    }

    /** Белые частицы, идущие зигзагом вверх — «силуэт молнии». */
    private void lightningParticles(World world, Location strike) {
        double x = strike.getX();
        double z = strike.getZ();
        for (int h = 0; h < 6; h++) {
            x += ThreadLocalRandom.current().nextDouble(-0.4, 0.4);
            z += ThreadLocalRandom.current().nextDouble(-0.4, 0.4);
            world.spawnParticle(Particle.END_ROD, x, strike.getY() + h, z, 1, 0, 0, 0, 0);
        }
        world.spawnParticle(Particle.FLASH, strike, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.WHITE_SMOKE, strike, 12, 0.5, 0.5, 0.5, 0.0);
    }

    private void thunderSounds(Location at, double radius) {
        for (Player player : playersIn(at, radius)) {
            player.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 3f, 0.7f);
        }
    }

    // ---------- небесное послание (TextDisplay-фраза высоко в небе) ----------

    private static final int SKY_PHRASE_MAX_LEN = 48;

    /**
     * Пишет фразу высоко в небе над админом: основная строка — гигантские
     * вечно «скачущие» символы (шрифт жителей {@code minecraft:illageralt} +
     * обфускация — глифы случайно подменяются каждый тик независимо от того,
     * поддерживает ли сам шрифт кириллицу, т.к. обфускация просто берёт
     * случайный символ ИЗ ТОГО ЖЕ шрифта, а не рендерит исходные буквы), ниже —
     * подпись тем же текстом обычным читаемым шрифтом. Не требует ресурспака:
     * {@code illageralt} — ванильный шрифт, встроен в клиент.
     * {@code text == null} или пустая строка — используется последняя
     * сохранённая фраза ({@code sky-phrase.last-text} в config.yml).
     */
    private void skyPhrase(Player admin, String text) {
        try {
            String phrase = (text == null ? "" : text.trim())
                    .replace('&', ' ').replace('§', ' ');
            if (phrase.isEmpty()) {
                phrase = plugin.getConfig().getString("sky-phrase.last-text", "ОНИ СМОТРЯТ");
            }
            if (phrase.isBlank()) phrase = "ОНИ СМОТРЯТ";
            if (phrase.length() > SKY_PHRASE_MAX_LEN) phrase = phrase.substring(0, SKY_PHRASE_MAX_LEN);
            plugin.getConfig().set("sky-phrase.last-text", phrase);
            plugin.saveConfig();

            Location at = admin.getLocation();
            World world = at.getWorld();
            if (world == null) return;
            double soundRadius = 150;

            world.spawnParticle(Particle.FLASH, at.clone().add(0, 2, 0), 1, 0, 0, 0, 0);
            for (Player nearby : playersIn(at, soundRadius)) {
                nearby.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.AMBIENT, 1f, 0.6f);
                nearby.playSound(at, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.AMBIENT, 0.6f, 0.5f);
            }

            final String finalPhrase = phrase;
            Location runeSpot = at.clone().add(0, 90, 0);
            TextDisplay runes = world.spawn(runeSpot, TextDisplay.class, d -> {
                d.text(Component.text(finalPhrase, NamedTextColor.DARK_RED)
                        .decorate(TextDecoration.BOLD, TextDecoration.OBFUSCATED)
                        .font(Key.key("minecraft", "illageralt")));
                d.setBillboard(Display.Billboard.CENTER);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setShadowRadius(0f);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setGlowing(true);
                d.setGlowColorOverride(Color.fromRGB(140, 0, 0));
                d.setPersistent(false);
                d.setInvulnerable(true);
                d.setTransformation(new Transformation(
                        new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                        new Vector3f(9f, 9f, 9f), new AxisAngle4f()));
            });
            Location captionSpot = runeSpot.clone().add(0, -9, 0);
            TextDisplay caption = world.spawn(captionSpot, TextDisplay.class, d -> {
                d.text(Component.text(finalPhrase, NamedTextColor.WHITE).decorate(TextDecoration.BOLD));
                d.setBillboard(Display.Billboard.CENTER);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setShadowRadius(0f);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setPersistent(false);
                d.setInvulnerable(true);
                d.setTransformation(new Transformation(
                        new Vector3f(0f, 0f, 0f), new AxisAngle4f(),
                        new Vector3f(3f, 3f, 3f), new AxisAngle4f()));
            });

            int lifetimeTicks = Math.max(60, plugin.getConfig().getInt("sky-phrase.lifetime-seconds", 14) * 20);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (runes.isValid()) runes.remove();
                if (caption.isValid()) caption.remove();
            }, lifetimeTicks);

            shakeNearby(at, soundRadius, 2);
        } catch (Exception ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Эффект «Небесное послание» упал с исключением", ex);
        }
    }

    /** Вызов из команды {@code /gaid phrase <текст>} — публичный вход для GaidCommand. */
    public void skyPhraseFromCommand(Player admin, String text) {
        skyPhrase(admin, text);
    }

    // ---------- страх / глобальный страх ----------

    private void fear(Player admin, double radius) {
        List<Player> victims = playersIn(admin.getLocation(), radius);
        for (Player victim : victims) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 300, 0, true, false, true));
        }
        // шквал вардена + скрипка
        Location at = admin.getLocation();
        for (Player victim : victims) {
            victim.playSound(at, Sound.ENTITY_WARDEN_ROAR, SoundCategory.HOSTILE, 1.0f, 0.8f);
            // «скрипка» звучит ОТ САМОГО ИГРОКА (а не из блока-невидимки) и гаснет через 20 сек
            victim.playSound(victim, "music_disc.far", SoundCategory.RECORDS, 0.8f, 0.9f);
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin,
                    () -> victim.stopSound("music_disc.far", SoundCategory.RECORDS), 400L);
        }
        for (int i = 0; i < 4; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player victim : victims) {
                    if (!victim.isOnline()) continue;
                    Sound growing = switch ((int) Math.floor(Math.random() * 4)) {
                        case 0 -> Sound.ENTITY_WARDEN_HEARTBEAT;
                        case 1 -> Sound.ENTITY_WARDEN_LISTENING_ANGRY;
                        case 2 -> Sound.ENTITY_WARDEN_SNIFF;
                        default -> Sound.ENTITY_WARDEN_ANGRY;
                    };
                    victim.playSound(victim.getLocation(), growing, SoundCategory.HOSTILE, 1.0f, 0.8f);
                }
            }, 20L * i + 10L);
        }
        // тень накрывает каждую жертву: скалковые души стягиваются к ногам 4 волнами
        for (int wave = 0; wave < 4; wave++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player victim : victims) {
                    if (!victim.isOnline()) continue;
                    Location vl = victim.getLocation();
                    victim.getWorld().spawnParticle(Particle.SCULK_SOUL,
                            vl.clone().add(0, 1.2, 0), 22, 1.6, 1.0, 1.6, 0.03);
                    victim.getWorld().spawnParticle(Particle.SMOKE, vl,
                            14, 1.2, 0.3, 1.2, 0.02);
                }
            }, wave * 15L);
        }
        // стук когтей по камню под ногами у каждого — «оно где-то рядом»
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player victim : victims) {
                if (victim.isOnline()) {
                    victim.playSound(victim.getLocation(), Sound.ENTITY_WARDEN_STEP,
                            SoundCategory.HOSTILE, 0.9f, 0.6f);
                }
            }
        }, 50L);
        admin.sendMessage(Msg.color("&5Страх (" + (int) radius + " блоков) запущен: "
                + victims.size() + " игроков."));
    }

    // ---------- открытие ада ----------

    private static final Material[] HELL_MIX = {
        Material.MAGMA_BLOCK, Material.NETHERRACK, Material.GLOWSTONE,
        Material.CRYING_OBSIDIAN, Material.OBSIDIAN, Material.BLACKSTONE};

    /** Сценическое открытие ада (~20 секунд): вертикальный круг 4 радиуса. */
    private void openHell(Player admin) {
        World world = admin.getWorld();
        final int by = admin.getLocation().getBlockY() - 1;
        final int bx = admin.getLocation().getBlockX();
        final int bz = admin.getLocation().getBlockZ();
        // стена перпендикулярна взгляду админа: смотрим вдоль X -> стена через Z и наоборот
        double yawRad = Math.toRadians(admin.getLocation().getYaw());
        boolean wallAlongX = Math.abs(Math.cos(yawRad)) > Math.abs(Math.sin(yawRad));
        final long savedTime = world.getTime();
        final Map<Block, Material> original = new IdentityHashMap<>();

        // разрыв мира рвёт поверхность: кратер под кругом ада
        Bukkit.getScheduler().runTaskLater(plugin, () -> crater(world,
                new Location(world, bx, by, bz), 3), 40L);
        new BukkitRunnable2().start(this, world, bx, by, bz, savedTime, original, wallAlongX);
    }

    /** Запись очередной клетки круга (в владении анимации). */
    static Block claim(Map<Block, Material> original, World world, int x, int y, int z) {
        Block block = world.getBlockAt(x, y, z);
        original.computeIfAbsent(block, Block::getType);
        return block;
    }

    /** Точки вертикального кольца на стене (без дублей). alongX: u -> x, иначе u -> z. */
    static List<int[]> circleWall(int cu, int cy, int radius) {
        List<int[]> out = new ArrayList<>();
        int steps = Math.max(12, radius * 8);
        java.util.HashSet<Long> seen = new java.util.HashSet<>();
        for (int i = 0; i < steps; i++) {
            double a = (Math.PI * 2 * i) / steps;
            int u = cu + (int) Math.round(Math.cos(a) * radius);
            int v = cy + (int) Math.round(Math.sin(a) * radius);
            long key = (((long) u) << 32) | (v & 0xFFFFFFFFL);
            if (seen.add(key)) out.add(new int[]{u, v});
        }
        return out;
    }

    private int floorY(World world, int baseY, int x, int z) {
        int hi = world.getHighestBlockYAt(x, z) - 1;
        return Math.max(baseY - 2, Math.min(baseY + 3, hi));
    }

    // ---------- сервис ----------

    private List<Player> playersIn(Location center, double radius) {
        List<Player> out = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld().equals(center.getWorld())
                    && player.getLocation().distanceSquared(center) <= radius * radius) {
                out.add(player);
            }
        }
        return out;
    }

    /** «Тряска экрана»: тройной наклон камеры хurt-анимацией. */
    private void shakeNearby(Location center, double radius, int times) {
        for (int i = 0; i < times; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player player : playersIn(center, radius)) {
                    player.playHurtAnimation(90);
                }
            }, i * 10L);
        }
    }

    // ---------- скалковые острова ----------

    private static final Material[] ISLAND_TOP_PLANT = {
        Material.NETHER_SPROUTS, Material.NETHER_SPROUTS, Material.NETHER_SPROUTS, Material.SCULK_SENSOR
    };

    private void sculkIslandSmall(Player admin) {
        sculkIsland(admin, 16, 11, 3, ISLAND_GRASS, sculkBiome(), "voidquirks:sculk_island");
    }
    private void sculkIslandMedium(Player admin) {
        sculkIsland(admin, 32, 18, 7, ISLAND_GRASS, sculkBiome(), "voidquirks:sculk_island");
    }
    private void sculkIslandLarge(Player admin) {
        sculkIsland(admin, 70, 30, 16, ISLAND_GRASS, sculkBiome(), "voidquirks:sculk_island");
    }

    /** Скалк-цитадель: тот же остров, но трава темнее (отдельная текстура) и свой, более мрачный биом. */
    private void sculkCitadel(Player admin) {
        sculkIsland(admin, 45, 24, 10, CITADEL_GRASS, citadelBiome(), "voidquirks:sculk_citadel");
    }

    /**
     * Наш скалковый биом из датапака (voidquirks:sculk_island) — если сервер ещё не
     * перезапускали после установки датапака, реестр биомов его не знает, вернёт null
     * (тогда остров строится без спец-окраски травы/тумана, просто скалк-блоком).
     */
    private org.bukkit.block.Biome sculkBiome() {
        return biomeByKey("voidquirks:sculk_island");
    }

    /** Наш розовый биом Зароликобиома (voidquirks:zaykrol_grove) — та же логика, что и sculkBiome(). */
    private org.bukkit.block.Biome zaykrolBiome() {
        return biomeByKey("voidquirks:zaykrol_grove");
    }

    /**
     * Зароликобиом: розовая роща из настоящих вишнёвых деревьев вокруг админа —
     * НЕ плавучий остров (в отличие от скалковых островов), а обычная наземная
     * терраформация: земля под рощей выравнивается в травяной блок, сверху
     * иногда розовые лепестки/трава, по кругу растут вишнёвые деревья. В отличие
     * от ванильной Вишнёвой рощи (у неё спавны мобов отключены специально) — наш
     * биом спавнит кроликов (см. zaykrol_grove.json), а сразу после постройки
     * рощи туда же заселяется колония Зайцекролов.
     */
    private void zaykrolGrove(Player admin) {
        Location at = admin.getLocation();
        World world = at.getWorld();
        if (world == null) return;
        int cx = at.getBlockX();
        int cz = at.getBlockZ();
        int radius = 26;
        org.bukkit.block.Biome biome = zaykrolBiome();
        if (biome == null) {
            admin.sendMessage(Msg.color("&eЗароликобиом ещё не активен (нужен рестарт сервера после установки"
                    + " датапака) — туман/вода/небо будут обычными, но роща и кролики всё равно появятся."));
        } else {
            admin.sendMessage(Msg.color("&aЗароликобиом активен — роща в мире &f" + world.getName()
                    + "&a красится в voidquirks:zaykrol_grove (туман/вода/небо) и спавнит кроликов."));
        }

        List<int[]> columns = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double noise = ThreadLocalRandom.current().nextDouble(-1.2, 1.2);
                double d = Math.sqrt(dx * dx + dz * dz) + noise * 0.4;
                if (d > radius) continue;
                columns.add(new int[]{dx, dz});
            }
        }
        columns.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));

        world.playSound(at, Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1.2f, 1.6f);

        int batch = Math.max(1, columns.size() / 40);
        for (int i = 0; i < columns.size(); i += batch) {
            int from = i;
            int to = Math.min(columns.size(), i + batch);
            int ticks = 5 + i / batch;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int k = from; k < to; k++) {
                    int[] col = columns.get(k);
                    buildGroveColumn(world, cx + col[0], cz + col[1], biome);
                }
                int[] edge = columns.get(to - 1);
                int ty = world.getHighestBlockYAt(cx + edge[0], cz + edge[1]);
                world.spawnParticle(Particle.HAPPY_VILLAGER,
                        cx + edge[0] + 0.5, ty + 1.3, cz + edge[1] + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
            }, ticks);
        }

        int trees = 9;
        int finishTicks = 5 + columns.size() / batch + 10;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int t = 0; t < trees; t++) {
                double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                double d = ThreadLocalRandom.current().nextDouble(0, radius * 0.7);
                int tx = cx + (int) Math.round(Math.cos(a) * d);
                int tz = cz + (int) Math.round(Math.sin(a) * d);
                int ty = world.getHighestBlockYAt(tx, tz);
                cherryTree(world, tx, ty, tz);
            }
            world.spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0),
                    60, radius * 0.5, 2, radius * 0.5, 0.02);
            world.playSound(at, Sound.ENTITY_RABBIT_JUMP, SoundCategory.BLOCKS, 1.5f, 1.0f);
            // заселяем рощу колонией Зайцекролов — ровно как и планировалось для этого биома
            plugin.zayceTask().spawnColony(at.clone().add(0, 1, 0));
            admin.sendMessage(Msg.color("&d✿ &7Роща разрослась, в неё заселена колония Зайцекролов."));
        }, finishTicks);
    }

    /** Одна колонка Зароликобиома: земля -> травяной блок, иногда лепестки/трава сверху, красим биом. */
    private void buildGroveColumn(World world, int x, int z, org.bukkit.block.Biome biome) {
        // getHighestBlockYAt возвращает Y САМОГО верхнего сплошного блока земли
        int groundY = world.getHighestBlockYAt(x, z);
        Block ground = world.getBlockAt(x, groundY, z);
        if (canBuildOn(ground) && ground.getType() != Material.WATER && !ground.getType().isAir()) {
            ground.setType(Material.GRASS_BLOCK);
        }
        Block above = world.getBlockAt(x, groundY + 1, z);
        if (canBuildOn(above) && !above.getType().isAir()) {
            above.setType(Material.AIR);
        }
        if (above.getType().isAir() && ThreadLocalRandom.current().nextInt(5) == 0) {
            above.setType(ThreadLocalRandom.current().nextBoolean() ? Material.PINK_PETALS : Material.SHORT_GRASS);
        }
        if (biome != null) {
            for (int y = groundY - 2; y <= groundY + 4; y++) {
                world.setBiome(x, y, z, biome);
            }
        }
    }

    /** Настоящее вишнёвое дерево: ствол CHERRY_LOG + крона CHERRY_LEAVES, крона пошире и пониже дуба. */
    private void cherryTree(World world, int x, int groundY, int z) {
        int trunkHeight = 4 + ThreadLocalRandom.current().nextInt(3);
        for (int i = 1; i <= trunkHeight; i++) {
            Block b = world.getBlockAt(x, groundY + i, z);
            if (canBuildOn(b)) b.setType(Material.CHERRY_LOG);
        }
        int topY = groundY + trunkHeight;
        for (int dy = -1; dy <= 1; dy++) {
            int ringRadius = dy == 0 ? 2 : 1;
            for (int dx = -ringRadius; dx <= ringRadius; dx++) {
                for (int dz = -ringRadius; dz <= ringRadius; dz++) {
                    if (dx == 0 && dz == 0 && dy <= 0) continue; // не трогаем ствол
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > ringRadius + 0.4) continue;
                    Block b = world.getBlockAt(x + dx, topY + dy, z + dz);
                    if (b.getType().isAir()) b.setType(Material.CHERRY_LEAVES);
                }
            }
        }
        world.spawnParticle(Particle.HAPPY_VILLAGER, new Location(world, x + 0.5, topY + 1, z + 0.5),
                10, 1, 1, 1, 0.02);
    }

    /** Биом более тёмной «Скалк-цитадели» (voidquirks:sculk_citadel) — та же логика, что и sculkBiome(). */
    private org.bukkit.block.Biome citadelBiome() {
        return biomeByKey("voidquirks:sculk_citadel");
    }

    private org.bukkit.block.Biome biomeByKey(String namespacedKey) {
        try {
            org.bukkit.NamespacedKey key = org.bukkit.NamespacedKey.fromString(namespacedKey);
            if (key == null) return null;
            return org.bukkit.Registry.BIOME.get(key);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Можно ставить блоки острова сюда (не трогаем бедрок/защищённые/контейнеры/жидкости). */
    private static boolean canBuildOn(Block block) {
        return switch (block.getType()) {
            case BEDROCK, BARRIER, COMMAND_BLOCK, STRUCTURE_VOID,
                    CHEST, TRAPPED_CHEST, ENDER_CHEST, SPAWNER, END_PORTAL_FRAME, END_PORTAL,
                    NETHER_PORTAL, WATER, LAVA -> false;
            // STRUCTURE_BLOCK и JIGSAW сюда намеренно НЕ включены: это наши собственные
            // блоки-носители текстуры скалк-травы (см. ISLAND_GRASS / CITADEL_GRASS ниже),
            // их обязательно нужно уметь перестраивать/перекрывать как обычную землю острова.
            default -> true;
        };
    }

    /**
     * Скалковый остров: неровная круглая насыпь скалк-блоков «выезжает» из-под земли
     * на месте админа (от центра к краю, снизу вверх), плюс несколько скалк-деревьев.
     * radius — радиус острова, height — высота купола над исходной землёй, trees — сколько деревьев.
     */
    private void sculkIsland(Player admin, int radius, int height, int trees,
            Material topGrass, org.bukkit.block.Biome biome, String biomeKey) {
        Location at = admin.getLocation();
        World world = at.getWorld();
        if (world == null) return;
        int cx = at.getBlockX();
        int cz = at.getBlockZ();
        int groundY = world.getHighestBlockYAt(cx, cz);
        if (biome == null) {
            admin.sendMessage(Msg.color("&eСкалк-биом ещё не активен (нужен рестарт сервера после установки"
                    + " датапака) — туман/вода на острове будут обычными, но скалк-трава всё равно своя."));
        } else {
            admin.sendMessage(Msg.color("&aСкалк-биом активен — остров в мире &f" + world.getName()
                    + "&a красится в " + biomeKey + " (туман/вода/небо)."));
        }

        // предрасчёт формы купола с шероховатым краем (не идеальный круг)
        List<int[]> columns = new ArrayList<>();
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double noise = ThreadLocalRandom.current().nextDouble(-1.2, 1.2);
                double d = Math.sqrt(dx * dx + dz * dz) + noise * 0.4;
                if (d > radius) continue;
                double dome = Math.max(0, 1 - (d / radius) * (d / radius));
                int h = (int) Math.round(height * dome) + ThreadLocalRandom.current().nextInt(2);
                columns.add(new int[]{dx, dz, Math.max(1, h)});
            }
        }
        // от центра наружу — остров будто выталкивается снизу
        columns.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));

        // гул и тряска — земля вот-вот лопнет
        shakeNearby(at, radius * 4.0, Math.max(2, radius / 4));
        world.playSound(at, Sound.ENTITY_WARDEN_ROAR, SoundCategory.HOSTILE, 1.5f, 0.6f);
        world.playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.HOSTILE, 2f, 0.8f);

        int batch = Math.max(1, columns.size() / 40); // сколько столбцов строим за один тик
        for (int i = 0; i < columns.size(); i += batch) {
            int from = i;
            int to = Math.min(columns.size(), i + batch);
            int ticks = 10 + i / batch;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                int[] edge = columns.get(to - 1);
                for (int k = from; k < to; k++) {
                    int[] col = columns.get(k);
                    buildIslandColumn(world, cx + col[0], cz + col[1], col[2], biome, topGrass);
                }
                int tipGround = world.getHighestBlockYAt(cx + edge[0], cz + edge[1]);
                Location tip = new Location(world, cx + edge[0] + 0.5, tipGround + edge[2] + 1, cz + edge[1] + 0.5);
                world.spawnParticle(Particle.SCULK_SOUL, tip, 4, 0.3, 0.4, 0.3, 0.01);
                world.spawnParticle(Particle.ASH, tip, 3, 0.3, 0.3, 0.3, 0.01);
                if (ThreadLocalRandom.current().nextInt(3) == 0) {
                    world.playSound(tip, Sound.ENTITY_WARDEN_STEP, SoundCategory.BLOCKS, 1f, 0.7f);
                }
            }, ticks);
        }

        // деревья и финальный аккорд — когда остров уже вырос целиком
        int finishTicks = 10 + columns.size() / batch + 10;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int t = 0; t < trees; t++) {
                double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                double d = ThreadLocalRandom.current().nextDouble(0, radius * 0.55);
                int tx = cx + (int) Math.round(Math.cos(a) * d);
                int tz = cz + (int) Math.round(Math.sin(a) * d);
                int ty = world.getHighestBlockYAt(tx, tz);
                int trunk = 3 + ThreadLocalRandom.current().nextInt(Math.max(1, radius / 4));
                if (ThreadLocalRandom.current().nextBoolean()) {
                    sculkTree(world, tx, ty, tz, trunk);
                } else {
                    boneTree(world, tx, ty, tz, trunk);
                }
            }
            world.spawnParticle(Particle.SCULK_CHARGE_POP, at.clone().add(0, 1, 0),
                    40, radius * 0.5, 2, radius * 0.5, 0.02);
            world.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.BLOCKS, 1.5f, 1.0f);
        }, finishTicks);
    }

    /**
     * Блоки-носители текстуры скалк-травы. Раньше для этого использовался
     * REINFORCED_DEEPSLATE, но он ещё и генерируется ВАНИЛЬНО в Древних городах —
     * рескин ломал внешний вид вообще всех Ancient City на сервере, не только наших
     * островов. JIGSAW и STRUCTURE_BLOCK никогда не генерируются естественно и
     * недоступны игрокам без креатива/команд — безопасные "пустые холсты" под текстуру.
     * Обычный остров — ISLAND_GRASS (светлая трава), Скалк-цитадель — CITADEL_GRASS
     * (на 25% темнее, отдельная текстура).
     */
    private static final Material ISLAND_GRASS = Material.JIGSAW;
    private static final Material CITADEL_GRASS = Material.STRUCTURE_BLOCK;

    /**
     * Один столбец острова: тёмный камень внизу, скалк-масса в толще, на самом верху —
     * настоящий блок скалк-травы (новая текстура из ресурспака, не просто перекраска
     * ванильного блока). Если скалк-биом уже активен (датапак подхвачен рестартом
     * сервера) — ещё и вода/туман/небо вокруг острова тонируются в его цвета.
     */
    private void buildIslandColumn(World world, int x, int z, int height,
            org.bukkit.block.Biome biome, Material topGrass) {
        // высота земли СВОЯ для каждой колонки — иначе на неровном рельефе (у воды,
        // на склоне) остров рвётся/зависает в воздухе на краях
        int groundY = world.getHighestBlockYAt(x, z);
        int baseDepth = 2;
        int minY = world.getMinHeight();
        int fromY = Math.max(minY, groundY - baseDepth);
        int toY = groundY + height;
        for (int y = fromY; y <= toY; y++) {
            Block block = world.getBlockAt(x, y, z);
            if (!canBuildOn(block)) continue;
            if (y < groundY - baseDepth + 1) {
                block.setType(ThreadLocalRandom.current().nextBoolean() ? Material.DEEPSLATE : Material.TUFF);
            } else if (y == toY) {
                block.setType(topGrass); // скалк-травяной блок — своя текстура
                scheduleWitherRoseGrowth(world, x, y + 1, z, topGrass);
            } else {
                block.setType(Material.SCULK);
            }
        }
        if (biome != null) {
            for (int y = fromY; y <= toY + 2; y++) {
                world.setBiome(x, y, z, biome);
            }
        }
        // чуть ниже поверхности — иногда скалк-катализатор, сверху — редкое растеньице сразу
        if (toY - 1 >= fromY) {
            Block sub = world.getBlockAt(x, toY - 1, z);
            if (sub.getType() == Material.SCULK && ThreadLocalRandom.current().nextInt(12) == 0) {
                sub.setType(Material.SCULK_CATALYST);
            }
        }
        Block above = world.getBlockAt(x, toY + 1, z);
        if (above.getType().isAir() && ThreadLocalRandom.current().nextInt(3) == 0) {
            above.setType(ISLAND_TOP_PLANT[ThreadLocalRandom.current().nextInt(ISLAND_TOP_PLANT.length)]);
        }
    }

    /**
     * Скалк-трава сама понемногу «прорастает» визер-розами: у каждого травяного блока
     * острова свой независимый случайный цикл 10-30 минут. Если место занято или остров
     * (чанк) не загружен — просто пробуем в следующий раз, растение не теряется навсегда.
     */
    private void scheduleWitherRoseGrowth(World world, int x, int y, int z, Material topGrass) {
        int delayTicks = ThreadLocalRandom.current().nextInt(10 * 60 * 20, 30 * 60 * 20 + 1);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                scheduleWitherRoseGrowth(world, x, y, z, topGrass);
                return;
            }
            Block base = world.getBlockAt(x, y - 1, z);
            if (base.getType() != topGrass) return; // блок сломали/заменили — цикл прекращаем
            Block spot = world.getBlockAt(x, y, z);
            if (spot.getType().isAir() && ThreadLocalRandom.current().nextInt(10) < 7) {
                spot.setType(Material.WITHER_ROSE);
                world.spawnParticle(Particle.SCULK_SOUL, spot.getLocation().add(0.5, 0.3, 0.5),
                        6, 0.2, 0.2, 0.2, 0.01);
            }
            scheduleWitherRoseGrowth(world, x, y, z, topGrass);
        }, delayTicks);
    }

    /**
     * Скалк-саженец — отдельный предмет (не настоящий дуб-саженец, ПОМЕЧЕН отдельно
     * через PDC/custom model data, как и другие магические предметы плагина). ПКМ по
     * блоку с ним в руке — мгновенно выращивает скалк-дерево на этом месте и тратит
     * 1 саженец. Это не ванильный рост (нет смысла городить фейковый блок-саженец
     * ради декоративной анимации) — дерево появляется сразу, с тем же эффектом,
     * что и на скалк-острове.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSaplingUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = event.getItem();
        if (!me.darkz70.quirks.mechanic.SculkWood.isSaplingItem(hand)) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        Block above = clicked.getRelative(org.bukkit.block.BlockFace.UP);
        if (!above.getType().isAir()) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        World world = above.getWorld();
        int trunk = 3 + ThreadLocalRandom.current().nextInt(4);
        sculkTree(world, above.getX(), above.getY(), above.getZ(), trunk);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, above.getLocation().add(0.5, 1, 0.5), 25, 1, 1, 1, 0.02);
        world.playSound(above.getLocation(), Sound.BLOCK_SCULK_SENSOR_CLICKING, SoundCategory.BLOCKS, 1f, 1f);
        if (player.getGameMode() != org.bukkit.GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
    }

    /**
     * Скалк-дерево: ствол из настоящего нового блока «скалк-бревно» + крона из
     * «скалк-листвы» (см. {@link me.darkz70.quirks.mechanic.SculkWood}) — это НЕ
     * перекрашенная ванильная древесина, а отдельные блоки на редких состояниях
     * NOTE_BLOCK, ни с чем в игре не пересекаются.
     */
    private void sculkTree(World world, int x, int groundY, int z, int trunkHeight) {
        for (int i = 1; i <= trunkHeight; i++) {
            Block b = world.getBlockAt(x, groundY + i, z);
            if (canBuildOn(b)) {
                me.darkz70.quirks.mechanic.SculkWood.place(b, me.darkz70.quirks.mechanic.SculkWood.Type.LOG);
            }
        }
        int topY = groundY + trunkHeight;
        int[][] offsets = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int[] off : offsets) {
            for (int dy = 0; dy <= 1; dy++) {
                Block b = world.getBlockAt(x + off[0], topY + dy, z + off[1]);
                boolean center = Math.abs(off[0]) + Math.abs(off[1]) <= 1;
                if (b.getType().isAir() && (center || ThreadLocalRandom.current().nextBoolean())) {
                    me.darkz70.quirks.mechanic.SculkWood.place(b, me.darkz70.quirks.mechanic.SculkWood.Type.LEAVES);
                }
            }
        }
        world.spawnParticle(Particle.SCULK_SOUL, new Location(world, x + 0.5, topY + 1, z + 0.5),
                20, 1, 1, 1, 0.02);
    }

    /** Костяное дерево: кривой ствол из костяных блоков с торчащими «ветвями»-антеннами. */
    private void boneTree(World world, int x, int groundY, int z, int trunkHeight) {
        for (int i = 1; i <= trunkHeight; i++) {
            Block b = world.getBlockAt(x, groundY + i, z);
            if (canBuildOn(b)) {
                b.setType(Material.BONE_BLOCK);
                orientBone(b, org.bukkit.Axis.Y);
            }
        }
        int topY = groundY + trunkHeight;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        int branches = 3 + ThreadLocalRandom.current().nextInt(3);
        for (int i = 0; i < branches; i++) {
            int[] dir = dirs[ThreadLocalRandom.current().nextInt(dirs.length)];
            int by = topY - ThreadLocalRandom.current().nextInt(Math.max(1, trunkHeight / 2 + 1));
            int len = 1 + ThreadLocalRandom.current().nextInt(2);
            int bx = x;
            int bz = z;
            int lastY = by;
            for (int s = 1; s <= len; s++) {
                bx += dir[0];
                bz += dir[1];
                lastY = by + s;
                Block b = world.getBlockAt(bx, lastY, bz);
                if (canBuildOn(b)) {
                    b.setType(Material.BONE_BLOCK);
                    orientBone(b, dir[0] != 0 && dir[1] != 0 ? org.bukkit.Axis.Y
                            : (dir[0] != 0 ? org.bukkit.Axis.X : org.bukkit.Axis.Z));
                }
            }
            Block tip = world.getBlockAt(bx, lastY + 1, bz);
            if (tip.getType().isAir() && ThreadLocalRandom.current().nextBoolean()) {
                tip.setType(Material.SCULK_SENSOR);
            }
        }
        world.spawnParticle(Particle.SCULK_SOUL, new Location(world, x + 0.5, topY + 1, z + 0.5),
                16, 1, 1, 1, 0.02);
        world.spawnParticle(Particle.CRIT, new Location(world, x + 0.5, topY + 0.5, z + 0.5),
                10, 0.6, 0.6, 0.6, 0.01);
    }

    /** Ставит ось у костяного блока (ствол — вертикально, ветви — по направлению). */
    private static void orientBone(Block block, org.bukkit.Axis axis) {
        var data = block.getBlockData();
        if (data instanceof org.bukkit.block.data.Orientable orientable) {
            orientable.setAxis(axis);
            block.setBlockData(orientable);
        }
    }

    private ItemStack btn(Material mat, String name, String... lore) {
        List<Component> lines = new ArrayList<>();
        for (String l : lore) lines.add(Msg.color(l));
        ItemStack stack = new ItemStack(mat);
        stack.editMeta(meta -> {
            meta.displayName(Msg.color(name));
            meta.lore(lines);
        });
        return stack;
    }



    /** Задача «Открытие ада»: тряска 12 сек, день/ночь и молнии 7 сек, ВЕРТИКАЛЬНЫЙ круг 4, рамка, портал. */
    private final class BukkitRunnable2 extends org.bukkit.scheduler.BukkitRunnable {

        private GaidFx fx;
        private World world;
        private Map<Block, Material> original;
        private boolean wallAlongX;
        private int bx, by, bz, maxR = 4, cy, cu, t = 0, r = 0;
        private long savedTime;
        private boolean dayNightRestored = false, portalDone = false;

        void start(GaidFx fx, World world, int bx, int by, int bz, long savedTime,
                   Map<Block, Material> original, boolean wallAlongX) {
            this.fx = fx; this.world = world;
            this.bx = bx; this.by = by; this.bz = bz;
            this.savedTime = savedTime; this.original = original;
            this.wallAlongX = wallAlongX;
            this.cy = by + maxR + 1;           // низ круга — на уровне земли
            this.cu = wallAlongX ? bx : bz;    // центр стены по горизонтали
            runTaskTimer(fx.plugin, 5L, 2L);
        }

        private Block at(int u, int y) {
            return world.getBlockAt(wallAlongX ? u : bx, y, wallAlongX ? bz : u);
        }

        private org.bukkit.Location locAt(int u, int y) {
            return new org.bukkit.Location(world,
                    (wallAlongX ? u : bx) + 0.5, y + 0.2, (wallAlongX ? bz : u) + 0.5);
        }

        @Override
        public void run() {
            t += 2;
            // 1) тряска всех экранов — 12 секунд
            if (t <= 240) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.playHurtAnimation((t / 2) % 2 == 0 ? 70 : -70);
                }
            }
            // 2) день/ночь скачут — первые 7 секунд
            if (t <= 140) {
                world.setTime((t / 10) % 2 == 0 ? 13000L : 1000L);
            } else if (!dayNightRestored) {
                world.setTime(savedTime);
                dayNightRestored = true;
            }
            // 3) молнии рядом с игроками — первые 7 секунд
            if (t <= 140 && t % 22 == 0) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    var p = player.getLocation().clone().add(
                            ThreadLocalRandom.current().nextDouble(-6, 6), 0,
                            ThreadLocalRandom.current().nextDouble(-6, 6));
                    world.strikeLightningEffect(p);
                    world.playSound(p, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 2f, 0.9f);
                }
            }
            // 4) вертикальный круг магмы: старый слой убирается
            if (t >= 140 && !portalDone) {
                if (r == 0) { r = 1; return; }
                if (r <= maxR) {
                    if (r > 1) {
                        for (int[] pt : circleWall(cu, cy, r - 1)) {
                            Block prev = at(pt[0], pt[1]);
                            Material back = original.get(prev);
                            if (back != null) prev.setType(back);
                        }
                    }
                    java.util.HashSet<String> seen = new java.util.HashSet<>();
                    for (int[] pt : circleWall(cu, cy, r)) {
                        Block block = at(pt[0], pt[1]);
                        if (!seen.add(block.getX() + ":" + block.getY() + ":" + block.getZ())) continue;
                        claim(original, world, block.getX(), block.getY(), block.getZ());
                        // лавовая вспышка + смена на магму
                        world.spawnParticle(Particle.LAVA, locAt(pt[0], pt[1]), 2, 0.2, 0.2, 0.2, 0);
                        if (canTurn(block)) block.setType(Material.MAGMA_BLOCK);
                    }
                    r++;
                } else {
                    // 5) окантовка: адская смесь (+ чернокамень)
                    for (int[] pt : circleWall(cu, cy, maxR)) {
                        Block block = at(pt[0], pt[1]);
                        claim(original, world, block.getX(), block.getY(), block.getZ());
                        block.setType(HELL_MIX[ThreadLocalRandom.current().nextInt(HELL_MIX.length)]);
                        world.spawnParticle(Particle.FLAME, locAt(pt[0], pt[1]), 6, 0.3, 0.3, 0.3, 0.02);
                    }
                    // 6) маленькие вертикальные разломы по краям стены
                    for (int off : new int[]{-(maxR + 2), -(maxR + 3), maxR + 2, maxR + 3}) {
                        int u = cu + off;
                        int gx = wallAlongX ? u : bx;
                        int gz = wallAlongX ? bz : u;
                        int gy = fx.floorY(world, by, gx, gz);
                        for (int h = 1; h <= 3; h++) {
                            Block rift = world.getBlockAt(gx, gy + h, gz);
                            if (canTurn(rift)) rift.setType(Material.MAGMA_BLOCK);
                            world.spawnParticle(Particle.LAVA, new org.bukkit.Location(world, gx + 0.5, gy + h + 0.6, gz + 0.5),
                                    2, 0.15, 0.15, 0.15, 0);
                        }
                    }
                    // 7) портал внутри круга (вертикальный, как стена)
                    for (int w = -1; w <= 0; w++) {
                        for (int h = -1; h <= 1; h++) {
                            at(cu + w, cy + h).setType(Material.NETHER_PORTAL);
                        }
                    }
                    var pLoc = locAt(cu, cy);
                    world.playSound(pLoc, Sound.BLOCK_PORTAL_AMBIENT, SoundCategory.BLOCKS, 2f, 0.7f);
                    world.spawnParticle(Particle.PORTAL, pLoc, 120, 1.5, 1.5, 1.5, 0.3);
                    portalDone = true;
                    cancel();
                }
            }
            if (t > 600) cancel(); // страховка
        }
    }

    // ---------- эффекты 7–25: больше про стык миров, плюс стихии ----------

    /** Портальный гул: стык миров слышен в 120 блоках + столб портальных частиц. */
    private void portalHum(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (Player hearer : playersIn(at, 120)) {
            hearer.playSound(at, Sound.BLOCK_PORTAL_AMBIENT, SoundCategory.BLOCKS, 2.4f, 0.6f);
            hearer.playSound(at, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 0.7f, 1.4f);
        }
        for (int i = 0; i < 15; i++) {
            final int h = i;
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    world.spawnParticle(Particle.PORTAL, at.clone().add(0, h, 0),
                            40, 0.9, 0.4, 0.9, 0.05), i * 4L);
        }
        shakeNearby(at, 40, 2);
    }

    /** Лавовый гейзер: столб брызг 25 блоков + обожжённое кольцо магмы. */
    private void lavaGeyser(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        int bx = at.getBlockX(); int by = at.getBlockY() - 1; int bz = at.getBlockZ();
        for (int i = 0; i < 20; i++) {
            final int w = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.LAVA, at.clone().add(0, 1 + w * 1.2, 0),
                        30, 0.4, 0.8, 0.4, 0.02);
                world.spawnParticle(Particle.FLAME, at.clone().add(0, 1 + w * 1.2, 0),
                        14, 0.3, 0.6, 0.3, 0.01);
                world.playSound(at.clone().add(0, w, 0), Sound.BLOCK_LAVA_POP,
                        SoundCategory.BLOCKS, 0.8f, 0.5f + w * 0.03f);
            }, i * 2L);
        }
        for (int i = 0; i < 12; i++) {
            double a = (Math.PI * 2 * i) / 12;
            Block ring = world.getBlockAt(bx + (int) Math.round(Math.cos(a) * 2), by,
                    bz + (int) Math.round(Math.sin(a) * 2));
            if (canTurn(ring)) ring.setType(Material.MAGMA_BLOCK);
        }
        shakeNearby(at, 50, 2);
    }

    /** Двойной разлом: две трещины в противоположные стороны по 14 блоков, рост по шагам. */
    private void doubleRift(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        int by = at.getBlockY() - 1;
        double base = Math.toRadians(player.getLocation().getYaw()) + Math.PI / 2;
        for (int side = 0; side < 2; side++) {
            double angle = base + (side == 0 ? Math.toRadians(30) : Math.toRadians(-30));
            for (int step = 1; step <= 14; step++) {
                final int fs = step;
                int px = at.getBlockX() + (int) Math.round(Math.cos(angle) * step);
                int pz = at.getBlockZ() + (int) Math.round(Math.sin(angle) * step);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    Block block = world.getBlockAt(px, by, pz);
                    if (!canTurn(block)) return;
                    block.setType(Material.MAGMA_BLOCK);
                    world.spawnParticle(Particle.LAVA, px + 0.5, by + 1.2, pz + 0.5, 3, 0.2, 0.1, 0.2, 0);
                    world.spawnParticle(Particle.SMOKE, px + 0.5, by + 1.1, pz + 0.5, 4, 0.15, 0.3, 0.15, 0.01);
                    world.playSound(new Location(world, px, by, pz), Sound.BLOCK_BASALT_BREAK,
                            SoundCategory.BLOCKS, 0.8f, 0.7f + fs * 0.02f);
                }, side * 8 + step * 2L);
            }
        }
        shakeNearby(at, 60, 3);
    }

    /** Колодец пустоты: крест-провал 6 глубины, плачущий обсидиан, луч END-частиц. */
    private void voidWell(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        int bx = at.getBlockX(); int by = at.getBlockY() - 1; int bz = at.getBlockZ();
        int[][] cross = {{0,0},{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] cell : cross) {
            for (int depth = 0; depth < 6; depth++) {
                Block b = world.getBlockAt(bx + cell[0], by - depth, bz + cell[1]);
                if (canTurn(b) && b.getType() != Material.AIR) b.setType(Material.AIR);
            }
        }
        int[][] rim = {{2,0},{-2,0},{0,2},{0,-2},{1,1},{-1,1},{1,-1},{-1,-1}};
        for (int[] cell : rim) {
            Block r = world.getBlockAt(bx + cell[0], by, bz + cell[1]);
            if (canTurn(r)) r.setType(Material.CRYING_OBSIDIAN);
        }
        for (int i = 0; i < 12; i++) {
            final int h = i;
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    world.spawnParticle(Particle.END_ROD, at.clone().add(0, h * 0.8 + 0.5, 0),
                            6, 0.25, 0.25, 0.25, 0.01), i * 3L);
        }
        world.playSound(at, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 1f, 0.7f);
        world.spawnParticle(Particle.PORTAL, at, 80, 1.5, 0.5, 1.5, 0.04);
        shakeNearby(at, 40, 2);
    }

    /** Столб разлома: вертикальный шов магмы/чернокамня вверх на 8 блоков. */
    private void phaseScar(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        int bx = at.getBlockX(); int by = at.getBlockY() - 1; int bz = at.getBlockZ();
        for (int h = 0; h < 8; h++) {
            final int fh = h;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Block b = world.getBlockAt(bx, by + fh, bz);
                if (b.getType().isAir() || canTurn(b)) {
                    b.setType(fh % 2 == 0 ? Material.MAGMA_BLOCK : Material.BLACKSTONE);
                }
                world.spawnParticle(Particle.FLAME, bx + 0.5, by + fh + 0.5, bz + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
                world.spawnParticle(Particle.WHITE_SMOKE, bx + 0.5, by + fh + 0.5, bz + 0.5, 5, 0.25, 0.25, 0.25, 0.01);
                world.playSound(new Location(world, bx, by + fh, bz), Sound.BLOCK_BASALT_BREAK,
                        SoundCategory.BLOCKS, 0.9f, 0.6f + fh * 0.06f);
            }, h * 3L);
        }
        for (Player near : playersIn(at, 60)) {
            near.playSound(at, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, SoundCategory.BLOCKS, 1.2f, 0.5f);
        }
    }

    /** Варп-искажение: тошнота всем в 30 блоках + портальная карусель частиц. */
    private void warpDistortion(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (Player victim : playersIn(at, 30)) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 100, 2, true, false, true));
        }
        for (int i = 0; i < 10; i++) {
            final int w = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double a = w * 0.6;
                Location spot = at.clone().add(Math.cos(a) * (2 + w * 0.3), 1 + w * 0.2, Math.sin(a) * (2 + w * 0.3));
                world.spawnParticle(Particle.PORTAL, spot, 30, 0.2, 0.2, 0.2, 0.06);
                world.spawnParticle(Particle.REVERSE_PORTAL, spot, 20, 0.2, 0.2, 0.2, 0.04);
            }, i * 3L);
        }
        world.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.4f);
    }

    /** Цунами тьмы: тьма всем в 50 блоках на 8 сек + три вала скалковых душ. */
    private void darknessTsunami(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (Player victim : playersIn(at, 50)) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 160, 0, true, false, true));
        }
        for (int wave = 0; wave < 3; wave++) {
            final double r = 4 + wave * 4;
            final int fw = wave;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < 48; i++) {
                    double a = (Math.PI * 2 * i) / 48;
                    world.spawnParticle(Particle.SCULK_SOUL,
                            at.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 2, 0.1, 0.2, 0.1, 0.005);
                }
                world.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.HOSTILE,
                        0.8f, 0.6f + fw * 0.1f);
            }, wave * 8L);
        }
    }

    /** Молния в небо: обратный разряд уходит вверх, сухой громовой щелчок. */
    private void skyBolt(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int h = 0; h < 18; h++) {
            final int fh = h;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double jig = ThreadLocalRandom.current().nextDouble(-0.4, 0.4);
                world.spawnParticle(Particle.END_ROD,
                        at.getX() + jig, at.getY() + fh * 1.2, at.getZ() + jig, 2, 0.05, 0.05, 0.05, 0);
            }, h * 2L);
        }
        world.spawnParticle(Particle.FLASH, at.clone().add(0, 2, 0), 1, 0, 0, 0, 0);
        for (Player near : playersIn(at, 90)) {
            near.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 2f, 1.3f);
        }
    }

    /** Пульс пустоты: кольцо SCULK-заряда + соник-бум. */
    private void voidPulse(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int ring = 0; ring < 4; ring++) {
            final double r = 3 + ring * 3;
            final int fr = ring;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < 40; i++) {
                    double a = (Math.PI * 2 * i) / 40;
                    world.spawnParticle(Particle.SCULK_CHARGE,
                            at.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0.05, 0.1, 0.05, 0);
                }
                world.playSound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE,
                        1.0f, 0.7f + fr * 0.1f);
            }, ring * 5L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player near : playersIn(at, 60)) {
                near.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, 1.2f, 0.7f);
            }
        }, 26L);
        shakeNearby(at, 50, 3);
    }

    /** Пепельная буря: 10 секунд пепла в 25 блоках. */
    private void ashStorm(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int t = 0; t < 20; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.ASH, at.clone().add(0, 6, 0), 260, 25, 5, 25, 0.01);
                world.spawnParticle(Particle.SMOKE, at.clone().add(0, 5, 0), 60, 22, 4, 22, 0.005);
            }, t * 10L);
        }
    }

    /** Порыв гаста: крик у всех шестидесяти блоков, огненный дуговой след, хлопок взрыва. */
    private void ghastBurst(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (Player near : playersIn(at, 60)) {
            near.playSound(at, Sound.ENTITY_GHAST_WARN, SoundCategory.HOSTILE, 1.4f, 0.8f);
        }
        for (int i = 0; i < 16; i++) {
            double a = (Math.PI * 2 * i) / 16;
            world.spawnParticle(Particle.FLAME, at.clone().add(Math.cos(a) * 4, 1.5, Math.sin(a) * 4),
                    6, 0.2, 0.2, 0.2, 0.01);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Location boom = at.clone().add(0, 7, 0);
            world.spawnParticle(Particle.EXPLOSION_EMITTER, boom, 2, 0.2, 0.2, 0.2, 0);
            world.playSound(boom, Sound.ENTITY_GHAST_SHOOT, SoundCategory.HOSTILE, 1.6f, 0.7f);
            for (Player near : playersIn(at, 60)) {
                near.playSound(boom, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.0f, 0.9f);
            }
        }, 25L);
    }

    /** Огненный купол: полусфера из частиц огня-душ вокруг точки 8 секунд (без блоков). */
    private void fireDome(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int t = 0; t < 16; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < 40; i++) {
                    double phi = Math.PI * i / 40;
                    double theta = Math.PI * 2 * ((i * 37) % 40) / 40.0;
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME,
                            at.clone().add(Math.sin(phi) * Math.cos(theta) * 4,
                                    Math.abs(Math.cos(phi)) * 4, Math.sin(phi) * Math.sin(theta) * 4),
                            1, 0.05, 0.05, 0.05, 0);
                }
            }, t * 10L);
        }
        world.playSound(at, Sound.ITEM_FIRECHARGE_USE, 1.2f, 0.7f);
    }

    /** Дымовая завеса: столб дыма 12 высотой на 10 секунд. */
    private void smokeVeil(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int t = 0; t < 20; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    world.spawnParticle(Particle.WHITE_SMOKE, at.clone().add(0, 1, 0),
                            40, 0.5, 6, 0.5, 0.02), t * 10L);
        }
    }

    /** Искровой ливень: 8 секунд сыплются пламя-искры с неба в 15 блоках. */
    private void sparkRain(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int t = 0; t < 16; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () ->
                    world.spawnParticle(Particle.FLAME, at.clone().add(0, 8, 0),
                            160, 15, 1.5, 15, 0.02), t * 10L);
        }
    }

    /** Огненное кольцо: три расширяющихся круга пламени, свист огня. */
    private void fireRing(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int wave = 0; wave < 3; wave++) {
            final double r = 2 + wave * 2.5;
            final int fw = wave;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int i = 0; i < 44; i++) {
                    double a = (Math.PI * 2 * i) / 44;
                    world.spawnParticle(Particle.FLAME,
                            at.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 1, 0.05, 0.15, 0.05, 0);
                }
                world.playSound(at, Sound.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS,
                        1.0f, 0.6f + fw * 0.15f);
            }, wave * 6L);
        }
        shakeNearby(at, 30, 2);
    }

    /** Кровавый дождь: тёплые капли лавы с неба в 15 блоках 8 секунд. */
    private void lavaRain(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int t = 0; t < 16; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.DRIPPING_LAVA, at.clone().add(0, 7, 0), 90, 15, 1, 15, 0.01);
                world.spawnParticle(Particle.FALLING_LAVA, at.clone().add(0, 7, 0), 60, 15, 1, 15, 0.01);
            }, t * 10L);
        }
    }

    /** Землетрясение: шесть ударов тряски + качающийся грохот гравия кругом. */
    private void quake(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        shakeNearby(at, 40, 6);
        for (int wave = 0; wave < 4; wave++) {
            final int fw = wave;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player near : playersIn(at, 40)) {
                    near.playSound(at, Sound.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 1.4f, 0.6f + fw * 0.1f);
                    near.playSound(at, Sound.BLOCK_GRAVEL_STEP, SoundCategory.BLOCKS, 1.2f, 0.5f);
                }
            }, wave * 6L);
        }
    }

    /** Хор эндерменов: шесть телепортов по кругу + фиолетовые шлейфы. */
    private void enderChoir(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        for (int i = 0; i < 6; i++) {
            final int fi = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double a = (Math.PI * 2 * fi) / 6;
                Location spot = at.clone().add(Math.cos(a) * 5, 1, Math.sin(a) * 5);
                world.playSound(spot, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f + fi * 0.12f);
                world.spawnParticle(Particle.PORTAL, spot, 40, 0.4, 0.8, 0.4, 0.04);
                world.spawnParticle(Particle.REVERSE_PORTAL, at.clone().add(0, 1, 0), 24, 0.3, 0.6, 0.3, 0.02);
            }, i * 8L);
        }
    }

    /** Вспышка-разряд: мгновенная вспышка, глухой гром, магма-пыль от ног. */
    private void flashDischarge(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        world.spawnParticle(Particle.FLASH, at.clone().add(0, 2, 0), 1, 0, 0, 0, 0);
        for (Player near : playersIn(at, 120)) {
            near.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 2.5f, 1.5f);
        }
        for (int i = 0; i < 36; i++) {
            double a = (Math.PI * 2 * i) / 36;
            world.spawnParticle(Particle.FLAME, at.clone().add(Math.cos(a) * 1.5, 0.4, Math.sin(a) * 1.5),
                    2, 0.1, 0.15, 0.1, 0.005);
            world.spawnParticle(Particle.ASH, at.clone().add(Math.cos(a) * 2.2, 0.8, Math.sin(a) * 2.2),
                    1, 0.1, 0.2, 0.1, 0.005);
        }
    }

    // ---------- адский сад: постоянная площадка ----------

    /**
     * Адский сад: нейлиевое пятно (криммзон или ворп — выбирается случайно) с
     * грибными «деревьями» и светящимися грибами вырастает ПОСТОЯННО на месте
     * админа (как скалк-остров — не исчезает), затем из портальной дымки
     * появляется горстка адских тварей, охраняющих сад.
     */
    private void hellGarden(Player admin) {
        Location at = admin.getLocation();
        World world = at.getWorld();
        if (world == null) return;
        int cx = at.getBlockX();
        int cz = at.getBlockZ();
        int radius = 14;

        boolean crimson = ThreadLocalRandom.current().nextBoolean();
        Material nylium = crimson ? Material.CRIMSON_NYLIUM : Material.WARPED_NYLIUM;
        Material stem = crimson ? Material.CRIMSON_STEM : Material.WARPED_STEM;
        Material wart = crimson ? Material.NETHER_WART_BLOCK : Material.WARPED_WART_BLOCK;
        Material fungus = crimson ? Material.CRIMSON_FUNGUS : Material.WARPED_FUNGUS;
        Material roots = crimson ? Material.CRIMSON_ROOTS : Material.WARPED_ROOTS;

        shakeNearby(at, radius * 3.0, 3);
        world.playSound(at, Sound.ENTITY_HOGLIN_AMBIENT, SoundCategory.HOSTILE, 1.2f, 0.7f);
        world.playSound(at, Sound.ITEM_NETHER_WART_PLANT, SoundCategory.BLOCKS, 1f, 0.6f);
        world.spawnParticle(Particle.SOUL, at.clone().add(0, 1, 0), 30, 2, 1, 2, 0.02);

        // пятно нейлия с неровным краем — растёт от центра наружу
        List<int[]> patch = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double noise = ThreadLocalRandom.current().nextDouble(-1.5, 1.5);
                double d = Math.sqrt(dx * dx + dz * dz) + noise * 0.5;
                if (d > radius) continue;
                patch.add(new int[]{dx, dz});
            }
        }
        patch.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        int batch = Math.max(1, patch.size() / 30);
        for (int i = 0; i < patch.size(); i += batch) {
            int from = i;
            int to = Math.min(patch.size(), i + batch);
            int ticks = 5 + i / batch;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int k = from; k < to; k++) {
                    int[] col = patch.get(k);
                    int gx = cx + col[0];
                    int gz = cz + col[1];
                    int gy = world.getHighestBlockYAt(gx, gz) - 1;
                    Block ground = world.getBlockAt(gx, gy, gz);
                    if (canBuildOn(ground) && !ground.getType().isAir()) {
                        ground.setType(nylium);
                    }
                    Block above = ground.getRelative(0, 1, 0);
                    if (above.getType().isAir() && ThreadLocalRandom.current().nextInt(4) == 0) {
                        above.setType(roots);
                    }
                }
            }, ticks);
        }

        // грибные деревья, светящиеся грибы и финальный спавн охранителей сада
        int finishTicks = 5 + patch.size() / batch + 10;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int trees = 5 + ThreadLocalRandom.current().nextInt(4);
            for (int t = 0; t < trees; t++) {
                double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                double d = ThreadLocalRandom.current().nextDouble(0, radius * 0.7);
                int tx = cx + (int) Math.round(Math.cos(a) * d);
                int tz = cz + (int) Math.round(Math.sin(a) * d);
                int ty = world.getHighestBlockYAt(tx, tz);
                hellFungusTree(world, tx, ty, tz, stem, wart, fungus);
            }
            for (int i = 0; i < 6; i++) {
                double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
                double d = ThreadLocalRandom.current().nextDouble(0, radius * 0.9);
                int sx = cx + (int) Math.round(Math.cos(a) * d);
                int sz = cz + (int) Math.round(Math.sin(a) * d);
                int sy = world.getHighestBlockYAt(sx, sz);
                Block b = world.getBlockAt(sx, sy, sz);
                if (b.getType().isAir()) b.setType(Material.SHROOMLIGHT);
            }
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0, 1, 0),
                    40, radius * 0.5, 2, radius * 0.5, 0.02);
            world.playSound(at, Sound.ENTITY_HOGLIN_ANGRY, SoundCategory.HOSTILE, 1.5f, 0.8f);
            spawnHellMobs(world, at, radius);
        }, finishTicks);
    }

    /** Грибное «дерево» адского сада: стебель + шапка варт-блоков, на верхушке — фунгус. */
    private void hellFungusTree(World world, int x, int groundY, int z,
            Material stem, Material wart, Material fungus) {
        int height = 3 + ThreadLocalRandom.current().nextInt(4);
        for (int i = 1; i <= height; i++) {
            Block b = world.getBlockAt(x, groundY + i, z);
            if (canBuildOn(b)) b.setType(stem);
        }
        int topY = groundY + height;
        int[][] offsets = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int[] off : offsets) {
            for (int dy = 0; dy <= 1; dy++) {
                Block b = world.getBlockAt(x + off[0], topY + dy, z + off[1]);
                boolean center = Math.abs(off[0]) + Math.abs(off[1]) <= 1;
                if (b.getType().isAir() && (center || ThreadLocalRandom.current().nextBoolean())) {
                    b.setType(wart);
                }
            }
        }
        Block capTop = world.getBlockAt(x, topY + 2, z);
        if (capTop.getType().isAir()) capTop.setType(fungus);
        world.spawnParticle(Particle.CRIMSON_SPORE, new Location(world, x + 0.5, topY + 1, z + 0.5),
                10, 1, 1, 1, 0.01);
    }

    /** Охранители сада: пяток-другой типичных адских тварей по краю площадки. */
    private void spawnHellMobs(World world, Location at, int radius) {
        EntityType[] mobs = {EntityType.ZOMBIFIED_PIGLIN, EntityType.MAGMA_CUBE, EntityType.WITHER_SKELETON,
                EntityType.BLAZE, EntityType.HOGLIN, EntityType.PIGLIN_BRUTE};
        int count = 4 + ThreadLocalRandom.current().nextInt(3);
        for (int i = 0; i < count; i++) {
            double a = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            double d = ThreadLocalRandom.current().nextDouble(radius * 0.3, radius * 0.95);
            int mx = at.getBlockX() + (int) Math.round(Math.cos(a) * d);
            int mz = at.getBlockZ() + (int) Math.round(Math.sin(a) * d);
            int my = world.getHighestBlockYAt(mx, mz);
            Location spot = new Location(world, mx + 0.5, my + 1, mz + 0.5);
            EntityType type = mobs[ThreadLocalRandom.current().nextInt(mobs.length)];
            try {
                world.spawnEntity(spot, type);
                world.spawnParticle(Particle.FLAME, spot, 10, 0.3, 0.5, 0.3, 0.01);
            } catch (IllegalArgumentException ignored) {
                // мир/чанк не позволил заспавнить именно этот тип — пропускаем
            }
        }
    }
}
