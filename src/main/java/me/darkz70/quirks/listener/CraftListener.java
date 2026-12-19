package me.darkz70.quirks.listener;

import java.util.ArrayList;
import java.util.List;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.Quirk;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.magic.Element;
import me.darkz70.quirks.mechanic.BrewTree;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.Nullable;

/**
 * Крафты v1.0:
 * - Зарегистрированные (видимые): супер-удобрение (2 костной муки, только Фермер),
 *   кристалл фокуса, 6 книг стихий, 5 книг прокачки.
 * - Скрытые: ВСЕ зелья дерева — ручной матчинг сетки в PrepareItemCraftEvent (BrewTree),
 *   плюс фокусировка предмета (кристалл + не-блок) и спектральные стрелы.
 */
public final class CraftListener implements Listener {

    public static NamespacedKey fertilizerKey;
    public static NamespacedKey firmwareKey;
    public static NamespacedKey tridentKey;
    public static NamespacedKey loupeKey;
    public static NamespacedKey superLoupeKey;
    public static NamespacedKey zaykrolnetKey;
    public static final java.util.List<NamespacedKey> elementBookKeys = new java.util.ArrayList<>();

    /** Выдать/забрать видимость рецепта удобрения у игрока. */
    public static void syncFertilizerRecipe(Player player, boolean farmer) {
        if (fertilizerKey == null) return;
        if (farmer) {
            player.discoverRecipe(fertilizerKey);
        } else {
            player.undiscoverRecipe(fertilizerKey);
        }
    }

    /** Выдать/забрать видимость рецепта прошивки медных големов (Инженер, со 2 ур.). */
    public static void syncFirmwareRecipe(Player player, boolean visible) {
        if (firmwareKey == null) return;
        if (visible) {
            player.discoverRecipe(firmwareKey);
        } else {
            player.undiscoverRecipe(firmwareKey);
        }
    }

    /** Выдать/забрать видимость рецепта усиленного трезубца (Земноводный). */
    public static void syncTridentRecipe(Player player, boolean visible) {
        if (tridentKey == null) return;
        if (visible) {
            player.discoverRecipe(tridentKey);
        } else {
            player.undiscoverRecipe(tridentKey);
        }
    }

    /** Выдать/забрать видимость рецептов книг стихий (причуда «Маг»). */
    public static void syncElementBookRecipes(Player player, boolean visible) {
        for (NamespacedKey key : elementBookKeys) {
            if (visible) {
                player.discoverRecipe(key);
            } else {
                player.undiscoverRecipe(key);
            }
        }
    }

    private final VoidQuirksPlugin plugin;

    public CraftListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------- зарегистрированные рецепты ----------

    public static void registerRecipes(VoidQuirksPlugin plugin) {
        // зачистка старых видимых рецептов зелий (до v1.0 они были в книге)
        Bukkit.removeRecipe(new NamespacedKey(plugin, "neutral_potion"));
        Bukkit.removeRecipe(new NamespacedKey(plugin, "sculk_antidote"));

        // варёное яйцо: печь / коптильня / костёр
        addCooking(plugin, "boiled_egg_furnace",
                new org.bukkit.inventory.FurnaceRecipe(new NamespacedKey(plugin, "boiled_egg_furnace"),
                        me.darkz70.quirks.mechanic.BrewTree.makeBoiledEgg(), Material.EGG, 0.35f, 200));
        addCooking(plugin, "boiled_egg_smoking",
                new org.bukkit.inventory.SmokingRecipe(new NamespacedKey(plugin, "boiled_egg_smoking"),
                        me.darkz70.quirks.mechanic.BrewTree.makeBoiledEgg(), Material.EGG, 0.35f, 100));
        addCooking(plugin, "boiled_egg_campfire",
                new org.bukkit.inventory.CampfireRecipe(new NamespacedKey(plugin, "boiled_egg_campfire"),
                        me.darkz70.quirks.mechanic.BrewTree.makeBoiledEgg(), Material.EGG, 0.35f, 600));

        // скалк-бревно -> 4 скалк-доски (настоящий новый блок, см. SculkWood)
        NamespacedKey sculkPlanksKey = new NamespacedKey(plugin, "sculk_planks_from_log");
        ItemStack sculkPlanksResult =
                me.darkz70.quirks.mechanic.SculkWood.makeItem(me.darkz70.quirks.mechanic.SculkWood.Type.PLANKS);
        sculkPlanksResult.setAmount(4);
        ShapelessRecipe sculkPlanks = new ShapelessRecipe(sculkPlanksKey, sculkPlanksResult);
        sculkPlanks.addIngredient(new RecipeChoice.ExactChoice(
                me.darkz70.quirks.mechanic.SculkWood.makeItem(me.darkz70.quirks.mechanic.SculkWood.Type.LOG)));
        add(sculkPlanksKey, sculkPlanks);

        // удобрение: 2 костной муки (только Фермер видит/крафтит)
        fertilizerKey = new NamespacedKey(plugin, "super_fertilizer");
        ShapelessRecipe fert = new ShapelessRecipe(fertilizerKey, makeFertilizer());
        fert.addIngredient(2, Material.BONE_MEAL);
        add(fertilizerKey, fert);

        // кристалл фокуса: 4 аметиста + 4 алмаза + 1 стекло — теперь фокус-предмет
        // НОВОЙ магии Арканы (наложение на любой предмет), доступен без причуды.
        ShapelessRecipe crystal = new ShapelessRecipe(new NamespacedKey(plugin, "focus_crystal"),
                BrewTree.makeFocusCrystal());
        crystal.addIngredient(4, Material.AMETHYST_SHARD);
        crystal.addIngredient(4, Material.DIAMOND);
        crystal.addIngredient(Material.GLASS);
        add(new NamespacedKey(plugin, "focus_crystal"), crystal);

        // Посох Стихий: блейз-род + 4 аметиста — фокус-предмет СТАРОЙ 6-стихийной
        // магии (требует причуду «Маг», см. prepareCraft/onCraft ниже).
        NamespacedKey elemStaffKey = new NamespacedKey(plugin, "elem_staff");
        ShapelessRecipe elemStaff = new ShapelessRecipe(elemStaffKey, BrewTree.makeElementStaff());
        elemStaff.addIngredient(Material.BLAZE_ROD);
        elemStaff.addIngredient(4, Material.AMETHYST_SHARD);
        add(elemStaffKey, elemStaff);
        elementBookKeys.add(elemStaffKey); // та же видимость, что у книг стихий — причуда «Маг»

        // 6 книг стихий: книга + 4 аметиста + катализатор стихии
        for (Element element : Element.values()) {
            if (element == Element.LIGHT || element == Element.DARK) {
                continue; // светлый и тёмный фолианты — только вершинами яично-океанской ветки
            }
            NamespacedKey elemBookKey = new NamespacedKey(plugin, "elem_book_" + element.id());
            ShapelessRecipe book = new ShapelessRecipe(elemBookKey, makeElementBook(element));
            book.addIngredient(Material.BOOK);
            book.addIngredient(4, Material.AMETHYST_SHARD);
            book.addIngredient(element.catalyst());
            add(elemBookKey, book);
            elementBookKeys.add(elemBookKey);
        }

        // книги прокачки
        ShapelessRecipe up1 = new ShapelessRecipe(new NamespacedKey(plugin, "up_book_1"), makeUpgradeBook(1));
        up1.addIngredient(Material.BOOK);
        up1.addIngredient(4, Material.AMETHYST_SHARD);
        up1.addIngredient(4, Material.COPPER_BLOCK);
        add(new NamespacedKey(plugin, "up_book_1"), up1);

        ShapelessRecipe up2 = new ShapelessRecipe(new NamespacedKey(plugin, "up_book_2"), makeUpgradeBook(2));
        up2.addIngredient(new RecipeChoice.ExactChoice(makeUpgradeBook(1)));
        up2.addIngredient(4, Material.AMETHYST_SHARD);
        up2.addIngredient(4, Material.IRON_BLOCK);
        add(new NamespacedKey(plugin, "up_book_2"), up2);

        ShapelessRecipe up3 = new ShapelessRecipe(new NamespacedKey(plugin, "up_book_3"), makeUpgradeBook(3));
        up3.addIngredient(Material.BOOK); // plain BOOK — так в спеке
        up3.addIngredient(4, Material.AMETHYST_SHARD);
        up3.addIngredient(4, Material.GOLD_BLOCK);
        add(new NamespacedKey(plugin, "up_book_3"), up3);

        ShapelessRecipe up4 = new ShapelessRecipe(new NamespacedKey(plugin, "up_book_4"), makeUpgradeBook(4));
        up4.addIngredient(new RecipeChoice.ExactChoice(makeUpgradeBook(3)));
        up4.addIngredient(4, Material.AMETHYST_SHARD);
        up4.addIngredient(4, Material.OBSIDIAN);
        add(new NamespacedKey(plugin, "up_book_4"), up4);

        ShapelessRecipe up5 = new ShapelessRecipe(new NamespacedKey(plugin, "up_book_5"), makeUpgradeBook(5));
        up5.addIngredient(new RecipeChoice.ExactChoice(makeUpgradeBook(4)));
        up5.addIngredient(4, Material.AMETHYST_SHARD);
        up5.addIngredient(4, Material.DIAMOND_BLOCK);
        add(new NamespacedKey(plugin, "up_book_5"), up5);

        // 12 фолиантов Арканы: книга + 4 аметиста + катализатор стихии — причуда
        // НЕ нужна, доступно любому игроку (единственный актуальный вид фолианта,
        // см. ArcanaItems#makeTome). Катализаторы для Света/Тьмы отличаются от
        // иконок стихий, чтобы не совпасть с рецептами старых книг Света/Тьмы
        // (обе системы используют GLOWSTONE/SCULK как символ, но рецепты разные).
        for (me.darkz70.quirks.arcana.Arcana element : me.darkz70.quirks.arcana.Arcana.values()) {
            Material catalyst = switch (element) {
                case LIGHT -> Material.GLOW_INK_SAC;
                case DARK -> Material.ECHO_SHARD;
                default -> element.icon();
            };
            NamespacedKey tomeKey = new NamespacedKey(plugin, "arcana_tome_" + element.id());
            ShapelessRecipe tome = new ShapelessRecipe(tomeKey, me.darkz70.quirks.arcana.ArcanaItems.makeTome(element));
            tome.addIngredient(Material.BOOK);
            tome.addIngredient(4, Material.AMETHYST_SHARD);
            tome.addIngredient(catalyst);
            add(tomeKey, tome);
        }

        // 5 книг прокачки Арканы — зеркалят прокачку старой магии (см.
        // ArcanaSystem#useUpgradeBook), но на других материалах, чтобы рецепты
        // не совпадали с up_book_1..5 старой системы.
        ShapelessRecipe aup1 = new ShapelessRecipe(new NamespacedKey(plugin, "arcana_up_book_1"), makeArcanaUpgradeBook(1));
        aup1.addIngredient(Material.BOOK);
        aup1.addIngredient(4, Material.AMETHYST_SHARD);
        aup1.addIngredient(4, Material.QUARTZ_BLOCK);
        add(new NamespacedKey(plugin, "arcana_up_book_1"), aup1);

        ShapelessRecipe aup2 = new ShapelessRecipe(new NamespacedKey(plugin, "arcana_up_book_2"), makeArcanaUpgradeBook(2));
        aup2.addIngredient(new RecipeChoice.ExactChoice(makeArcanaUpgradeBook(1)));
        aup2.addIngredient(4, Material.AMETHYST_SHARD);
        aup2.addIngredient(4, Material.LAPIS_BLOCK);
        add(new NamespacedKey(plugin, "arcana_up_book_2"), aup2);

        ShapelessRecipe aup3 = new ShapelessRecipe(new NamespacedKey(plugin, "arcana_up_book_3"), makeArcanaUpgradeBook(3));
        aup3.addIngredient(new RecipeChoice.ExactChoice(makeArcanaUpgradeBook(2)));
        aup3.addIngredient(4, Material.AMETHYST_SHARD);
        aup3.addIngredient(4, Material.EMERALD_BLOCK);
        add(new NamespacedKey(plugin, "arcana_up_book_3"), aup3);

        ShapelessRecipe aup4 = new ShapelessRecipe(new NamespacedKey(plugin, "arcana_up_book_4"), makeArcanaUpgradeBook(4));
        aup4.addIngredient(new RecipeChoice.ExactChoice(makeArcanaUpgradeBook(3)));
        aup4.addIngredient(4, Material.AMETHYST_SHARD);
        aup4.addIngredient(4, Material.CRYING_OBSIDIAN);
        add(new NamespacedKey(plugin, "arcana_up_book_4"), aup4);

        ShapelessRecipe aup5 = new ShapelessRecipe(new NamespacedKey(plugin, "arcana_up_book_5"), makeArcanaUpgradeBook(5));
        aup5.addIngredient(new RecipeChoice.ExactChoice(makeArcanaUpgradeBook(4)));
        aup5.addIngredient(4, Material.AMETHYST_SHARD);
        aup5.addIngredient(4, Material.NETHERITE_BLOCK);
        add(new NamespacedKey(plugin, "arcana_up_book_5"), aup5);

        // невидимый свет (4 шт): 4 факела + 1 стекло
        ShapelessRecipe invisLight = new ShapelessRecipe(new NamespacedKey(plugin, "invisible_light"),
                new ItemStack(Material.LIGHT, 4));
        invisLight.addIngredient(4, Material.TORCH);
        invisLight.addIngredient(Material.GLASS);
        add(new NamespacedKey(plugin, "invisible_light"), invisLight);

        // палочка отладки: 1 палка + 4 алмаза
        ShapelessRecipe debugStick = new ShapelessRecipe(new NamespacedKey(plugin, "debug_stick"),
                new ItemStack(Material.DEBUG_STICK, 1));
        debugStick.addIngredient(1, Material.STICK);
        debugStick.addIngredient(4, Material.DIAMOND);
        add(new NamespacedKey(plugin, "debug_stick"), debugStick);

        // сердце моря: 4 алмаза + 4 осколка призмарина + 1 золотой слиток
        ShapelessRecipe heartOfSea = new ShapelessRecipe(new NamespacedKey(plugin, "heart_of_the_sea"),
                new ItemStack(Material.HEART_OF_THE_SEA, 1));
        heartOfSea.addIngredient(4, Material.DIAMOND);
        heartOfSea.addIngredient(4, Material.PRISMARINE_SHARD);
        heartOfSea.addIngredient(1, Material.GOLD_INGOT);
        add(new NamespacedKey(plugin, "heart_of_the_sea"), heartOfSea);

        // прошивка медных големов есть только в версиях, где сам моб доступен.
        if (CopperGolemListener.isAvailable()) {
            firmwareKey = new NamespacedKey(plugin, "engineer_firmware");
            ShapelessRecipe firmware = new ShapelessRecipe(firmwareKey, CopperGolemListener.makeFirmware());
            firmware.addIngredient(1, Material.REDSTONE_BLOCK);
            firmware.addIngredient(1, Material.COPPER_BLOCK);
            add(firmwareKey, firmware);
        }

        // трезубец глубин: обычный трезубец + незеритовый слиток (только Земноводный)
        tridentKey = new NamespacedKey(plugin, "amphib_trident");
        ShapelessRecipe trident = new ShapelessRecipe(tridentKey, AmphibianListener.makeTrident());
        trident.addIngredient(1, Material.TRIDENT);
        trident.addIngredient(1, Material.NETHERITE_INGOT);
        add(tridentKey, trident);

        // сапоги фермера: 4 изумруда + 4 алмазные мотыги + алмазные сапоги
        // рецепт НИКОМУ не открывается (нет вызова discoverRecipe) — скрыт в книге рецептов,
        // но крафтится у любого, кто вручную соберёт сетку.
        NamespacedKey farmerBootsKey = new NamespacedKey(plugin, "farmer_boots");
        ShapelessRecipe farmerBoots = new ShapelessRecipe(farmerBootsKey, FarmerListener.makeFarmerBoots());
        farmerBoots.addIngredient(4, Material.EMERALD);
        farmerBoots.addIngredient(4, Material.DIAMOND_HOE);
        farmerBoots.addIngredient(1, Material.DIAMOND_BOOTS);
        add(farmerBootsKey, farmerBoots);

        // лупа: аметистовый осколок + подзорная труба + кисточка — память о последних 5
        // взаимодействиях с блоком. Рецепт скрыт в книге, пока игрок не скрафтит лупу
        // хотя бы раз вручную (discoverRecipe выдаётся в onCraft ниже).
        loupeKey = new NamespacedKey(plugin, "void_loupe");
        ShapelessRecipe loupe = new ShapelessRecipe(loupeKey, me.darkz70.quirks.mechanic.LoupeSystem.makeLoupe());
        loupe.addIngredient(1, Material.AMETHYST_SHARD);
        loupe.addIngredient(1, Material.SPYGLASS);
        loupe.addIngredient(1, Material.BRUSH);
        add(loupeKey, loupe);

        // супер лупа: отдельный крафт с нуля (НЕ апгрейд лупы) — те же 3 + незеритовый
        // слиток, помнит последние 15 взаимодействий. Тоже скрыта, открывается тем же
        // триггером (первый крафт обычной лупы).
        superLoupeKey = new NamespacedKey(plugin, "void_super_loupe");
        ShapelessRecipe superLoupe = new ShapelessRecipe(superLoupeKey, me.darkz70.quirks.mechanic.LoupeSystem.makeSuperLoupe());
        superLoupe.addIngredient(1, Material.AMETHYST_SHARD);
        superLoupe.addIngredient(1, Material.SPYGLASS);
        superLoupe.addIngredient(1, Material.BRUSH);
        superLoupe.addIngredient(1, Material.NETHERITE_INGOT);
        add(superLoupeKey, superLoupe);

        // Закролнет: золотой слиток + бумага + компас — карманный «интернет» зайцекролов
        // (/zayk), открыт всем игрокам сразу, без причуд и дополнительной разблокировки.
        zaykrolnetKey = new NamespacedKey(plugin, "zaykrolnet");
        ShapelessRecipe zaykrolnet = new ShapelessRecipe(zaykrolnetKey,
                me.darkz70.quirks.command.ZaykMenu.makeItem());
        zaykrolnet.addIngredient(1, Material.GOLD_INGOT);
        zaykrolnet.addIngredient(1, Material.PAPER);
        zaykrolnet.addIngredient(1, Material.COMPASS);
        add(zaykrolnetKey, zaykrolnet);
        // рецепт обещан «открытым всем сразу», но раньше никто не вызывал
        // discoverRecipe — рецепт существовал, но не появлялся в книге рецептов,
        // из-за чего выглядело, будто предмета вообще не существует. Открываем
        // его всем, кто уже онлайн (на случай горячей перезагрузки плагина);
        // новым игрокам — через onJoin ниже.
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.discoverRecipe(zaykrolnetKey);
        }
    }

    /** Закролнет открыт в книге рецептов любому зашедшему игроку — без причуд и условий. */
    @EventHandler
    public void onJoinDiscoverZaykrolnet(org.bukkit.event.player.PlayerJoinEvent event) {
        if (zaykrolnetKey != null) event.getPlayer().discoverRecipe(zaykrolnetKey);
    }

    /** Открыть игроку рецепты лупы и супер лупы (вызывается после первого крафта лупы). */
    public static void discoverLoupeRecipes(Player player) {
        if (loupeKey != null) player.discoverRecipe(loupeKey);
        if (superLoupeKey != null) player.discoverRecipe(superLoupeKey);
    }

    private static void addCooking(VoidQuirksPlugin plugin, String id, org.bukkit.inventory.CookingRecipe<?> recipe) {
        NamespacedKey key = new NamespacedKey(plugin, id);
        if (Bukkit.getRecipe(key) != null) Bukkit.removeRecipe(key);
        Bukkit.addRecipe(recipe);
    }

    private static void add(NamespacedKey key, ShapelessRecipe recipe) {
        if (Bukkit.getRecipe(key) != null) Bukkit.removeRecipe(key);
        Bukkit.addRecipe(recipe);
    }

    // ---------- предметы ----------

    private static ItemStack basePotion(PotionType type) {
        ItemStack item = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionType(type);
        item.setItemMeta(meta);
        return item;
    }

    /** Зелье «без эффекта» — база дерева. Рецепт скрыт (крафтится ручным матчингом). */
    public static ItemStack makeNeutral() {
        ItemStack item = basePotion(PotionType.WATER);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.displayName(Msg.color("&7Нейтрализованное зелье"));
        meta.lore(List.of(Msg.color("&7Тихое, безвредное, почти бесполезное.")));
        meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "neutral");
        var cmdneutral = meta.getCustomModelDataComponent();
        cmdneutral.setStrings(List.of("potion_neutral"));
        meta.setCustomModelDataComponent(cmdneutral);
        item.setItemMeta(meta);
        return item;
    }

    /** Антидот от скалка. Рецепт скрыт. */
    public static ItemStack makeAntidote() {
        ItemStack item = basePotion(PotionType.AWKWARD);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.displayName(Msg.color("&2Антидот от скалка"));
        meta.lore(List.of(Msg.color("&7Выпей, чтобы изгнать Скалк любого уровня.")));
        meta.setColor(Color.fromRGB(0x3B, 0xD3, 0x7A));
        meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "antidote");
        var cmdantidote = meta.getCustomModelDataComponent();
        cmdantidote.setStrings(List.of("potion_antidote"));
        meta.setCustomModelDataComponent(cmdantidote);
        item.setItemMeta(meta);
        return item;
    }

    /** Супер-удобрение Фермера — как 6 костной муки за раз. */
    public static ItemStack makeFertilizer() {
        ItemStack item = new ItemStack(Material.BONE_MEAL);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&6Супер-удобрение"));
            meta.lore(List.of(Msg.color("&7Будит всё поле: 15×15, двойное удобрение.")));
            meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "fertilizer");
        });
        return item;
    }

    /** Супер-морковь — пока она у тебя в руке, все зайцы в радиусе 100 блоков идут к тебе. */
    public static ItemStack makeSuperCarrot() {
        ItemStack item = new ItemStack(Material.GOLDEN_CARROT);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&6Супер морковь"));
            meta.lore(List.of(
                    Msg.color("&7Держи её в руке — все зайцы в радиусе &f100 &7блоков"),
                    Msg.color("&7бросят свои дела и пойдут к тебе.")));
            meta.getPersistentDataContainer().set(Keys.superCarrot, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    /** Конфетка — редкий дроп с мобов (20% шанс), чисто для радости. */
    public static ItemStack makeCandy() {
        ItemStack item = new ItemStack(Material.SUGAR);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&dКонфетка"));
            meta.lore(List.of(Msg.color("&7Сладкая награда за охоту.")));
            meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "candy");
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("candy")); // текстура из ресурспака
            meta.setCustomModelDataComponent(cmd);
        });
        return item;
    }

    /** Книга изучения стихии. */
    public static ItemStack makeElementBook(Element element) {
        ItemStack item = new ItemStack(Material.BOOK);
        item.editMeta(meta -> {
            meta.displayName(Msg.color("&bКнига стихии: " + element.emoji() + " &d" + element.display()));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            lore.add(Msg.color("&7ПКМ — изучить стихию."));
            if (element.requiresFourBooks()) {
                lore.add(Msg.color("&8Нужны 4 книги других стихий в инвентаре."));
            }
            meta.lore(lore);
            meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING,
                    "elem-book-" + element.id());
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("book_" + element.id()));
            meta.setCustomModelDataComponent(cmd);
        });
        return item;
    }

    /** Книга прокачки уровня магии. */
    public static ItemStack makeUpgradeBook(int tier) {
        int min = switch (tier) {
            case 1 -> 1;
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 30;
            default -> 40;
        };
        String[] names = {"", "&fМедная книга прокачки", "&7Железная книга прокачки",
            "&eЗолотая книга прокачки", "&8Обсидиановая книга прокачки", "&bАлмазная книга прокачки"};
        ItemStack item = new ItemStack(Material.BOOK);
        item.editMeta(meta -> {
            meta.displayName(Msg.color(names[tier] + " &7(от " + min + " ур.)"));
            meta.lore(List.of(Msg.color("&7ПКМ — +1 уровень магии.")));
            meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "upbook-" + tier);
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("upbook_" + tier));
            meta.setCustomModelDataComponent(cmd);
        });
        return item;
    }

    /**
     * Книга прокачки Арканы — зеркалит {@link #makeUpgradeBook} старой магии:
     * ПКМ тратит книгу и поднимает уровень ТЕКУЩЕЙ активной стихии игрока на 1,
     * в тех же диапазонах тиров (см. {@link me.darkz70.quirks.arcana.ArcanaSystem
     * #useUpgradeBook}). Причуда не нужна — доступно любому игроку.
     */
    public static ItemStack makeArcanaUpgradeBook(int tier) {
        int min = switch (tier) {
            case 1 -> 1;
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 30;
            default -> 40;
        };
        String[] names = {"", "&dКварцевая книга Арканы", "&9Лазуритовая книга Арканы",
            "&2Изумрудная книга Арканы", "&5Плачущая книга Арканы", "&8Незеритовая книга Арканы"};
        ItemStack item = new ItemStack(Material.BOOK);
        item.editMeta(meta -> {
            meta.displayName(Msg.color(names[tier] + " &7(от " + min + " ур.)"));
            meta.lore(List.of(Msg.color("&7ПКМ — +1 уровень Арканы (активной стихии).")));
            meta.getPersistentDataContainer().set(Keys.brewMark, PersistentDataType.STRING, "arcana-upbook-" + tier);
            var cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of("arcana_upbook_" + tier));
            meta.setCustomModelDataComponent(cmd);
        });
        return item;
    }

    // ---------- Prepare: скрытые рецепты ----------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        CraftingInventory inventory = event.getInventory();
        // Снимок результата, который сервер УЖЕ посчитал сам, до нашего вмешательства.
        // Для «сложных» рецептов (фейерверки, наконечные стрелы, карты, баннеры,
        // перекраска брони, починка в сетке и т.п.) Recipe.getResult() ниже по
        // коду всегда возвращает пустышку AIR — это официально задокументированное
        // поведение ComplexRecipe в Paper API, т.к. их настоящий итог сервер
        // считает динамически по содержимому сетки, а не берёт из шаблона рецепта.
        // Без этого снимка такие рецепты оставались с пустым слотом результата —
        // отсюда жалобы "фейерверки нельзя скрафтить" (и та же беда была бы у
        // наконечных стрел ванили, перекраски карт/баннеров/брони и т.д.).
        ItemStack vanillaComputed = inventory.getResult();
        inventory.setResult(null); // иначе возможны «залипшие» результаты при ручном матчинге
        if (!(event.getView().getPlayer() instanceof Player player)) return;

        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : inventory.getMatrix()) {
            if (stack != null && !stack.getType().isAir()) stacks.add(stack);
        }

        // 1) фокусировка предмета
        ItemStack fusion = BrewTree.focusFusion(stacks);
        if (fusion != null) {
            inventory.setResult(fusion);
            return;
        }

        // 2) дерево зелий — скрытый матчинг (нейтралка/основа доступны всем игрокам).
        // Бумага ни в один реальный рецепт не входит — её можно докинуть «сверху»
        // к любой уже верно собранной комбинации: тогда вместо зелья получится
        // исписанная книга с точным составом (чтобы показать/передать рецепт другим
        // игрокам). Без бумаги — всё крафтится ровно как раньше, без изменений.
        List<ItemStack> withoutPaper = new ArrayList<>();
        int paperCount = 0;
        for (ItemStack stack : stacks) {
            if (stack.getType() == Material.PAPER && !stack.hasItemMeta()) {
                paperCount++;
            } else {
                withoutPaper.add(stack);
            }
        }
        ItemStack brew = BrewTree.match(withoutPaper);
        if (brew != null) {
            inventory.setResult(paperCount > 0 ? BrewTree.makeRecipeNote(brew, withoutPaper) : brew);
            return;
        }

        // 3) ванильный результат выше был сброшен — вернём его из рецепта,
        //    но удобрение не-фермеру не показываем
        ItemStack serverResult = event.getRecipe() == null ? null : event.getRecipe().getResult();
        if (serverResult == null || serverResult.getType().isAir()) {
            // «Сложный» рецепт (фейерверки/наконечные стрелы/карты/баннеры/перекраска
            // брони и т.д.) — у него нет своих admin-гейтов (это чистая ваниль),
            // просто отдаём то, что сервер уже честно посчитал сам.
            if (vanillaComputed != null && !vanillaComputed.getType().isAir()) {
                inventory.setResult(vanillaComputed);
            }
            return;
        }
        if (BrewTree.tagged(serverResult, "fertilizer")
                && plugin.quirks().levelOf(player, Quirk.FARMER) == 0
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0
                && !me.darkz70.quirks.mechanic.RelicItems.hasVoidBlock(player.getInventory())) {
            return; // не-фермер (и не Админ, и не носитель Блока пустоты) не видит удобрение
        }
        String tag = BrewTree.markOf(serverResult);
        if (tag != null && tag.startsWith("upbook-") && !seesSecretBasics(player)) {
            return; // книги прокачки — только магам и Админам
        }
        if (tag != null && (tag.startsWith("elem-book-") || tag.equals("elem-staff"))
                && plugin.quirks().levelOf(player, Quirk.MAGE) == 0
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0) {
            return; // книги стихий + Посох Стихий (старая 6-стихийная магия) крафтит только причуда «Маг» (и Админ)
        }
        if (CopperGolemListener.isFirmware(serverResult)
                && plugin.quirks().levelOf(player, Quirk.ENGINEER) < 2
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0
                && !me.darkz70.quirks.mechanic.RelicItems.hasVoidBlock(player.getInventory())) {
            return; // прошивку собирает только Инженер со 2 ур. (и Админ, и носитель Блока пустоты)
        }
        if (AmphibianListener.isAmphibTrident(serverResult)
                && plugin.quirks().levelOf(player, Quirk.AMPHIBIAN) == 0
                && plugin.quirks().levelOf(player, Quirk.SCIENTIST) == 0
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0) {
            return; // трезубец глубин собирает Земноводный, Учёный (и Админ)
        }
        inventory.setResult(serverResult);
    }

    /** Маги (ур. 1+) и причуда Админ могут видеть/делать нейтралку, основу и улучшатели. */
    private boolean seesSecretBasics(Player player) {
        if (plugin.quirks().levelOf(player, Quirk.ADMIN) > 0) return true;
        var data = plugin.magic().data(player);
        return data != null && data.magicElement() != null && data.magicLevel() >= 1;
    }

    /** Супер-удобрение крафтит только Фермер. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack result = event.getInventory().getResult();
        if (BrewTree.tagged(result, "fertilizer") && plugin.quirks().levelOf(player, Quirk.FARMER) == 0
                && !me.darkz70.quirks.mechanic.RelicItems.hasVoidBlock(player.getInventory())) {
            event.setCancelled(true);
            Msg.send(player, "farmer-craft-denied");
            return;
        }
        if (CopperGolemListener.isFirmware(result) && plugin.quirks().levelOf(player, Quirk.ENGINEER) < 2
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0
                && !me.darkz70.quirks.mechanic.RelicItems.hasVoidBlock(player.getInventory())) {
            event.setCancelled(true);
            Msg.send(player, "engineer-firmware-craft-denied");
            return;
        }
        if (AmphibianListener.isAmphibTrident(result) && plugin.quirks().levelOf(player, Quirk.AMPHIBIAN) == 0
                && plugin.quirks().levelOf(player, Quirk.SCIENTIST) == 0
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0) {
            event.setCancelled(true);
            Msg.send(player, "amphib-trident-craft-denied");
            return;
        }
        String elemTag = BrewTree.markOf(result);
        if (elemTag != null && (elemTag.startsWith("elem-book-") || elemTag.equals("elem-staff"))
                && plugin.quirks().levelOf(player, Quirk.MAGE) == 0
                && plugin.quirks().levelOf(player, Quirk.ADMIN) == 0) {
            event.setCancelled(true);
            Msg.send(player, "mage-need-quirk");
            return;
        }
        // яично-океанская тройка: светлый фолиант ложится стеком, тёмный — бонусом
        if (result != null && "duo:dark".equals(result.getPersistentDataContainer()
                .get(Keys.brewTarget, org.bukkit.persistence.PersistentDataType.STRING))) {
            player.getInventory().addItem(makeElementBook(Element.DARK)).values()
                    .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            Msg.send(player, "foliants-duo");
        }
        // первый крафт лупы (любого тира) открывает оба рецепта в книге насовсем
        if (me.darkz70.quirks.mechanic.LoupeSystem.isLoupe(result)) {
            discoverLoupeRecipes(player);
        }
    }

    /** Супер-удобрение: ПКМ по грядке — 6 применений костной муки. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (!BrewTree.tagged(item, "fertilizer")) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;

        Player player = event.getPlayer();
        if (!me.darkz70.quirks.util.ScanUtil.tryUse(player.getUniqueId(), "fertilizer", 200)) return;

        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);

        // 15x15 вокруг точки — вдох для всего поля (два раза на клетку)
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                Block cell = clicked.getRelative(dx, 0, dz);
                cell.applyBoneMeal(event.getBlockFace());
                cell.applyBoneMeal(event.getBlockFace());
            }
        }
        item.setAmount(item.getAmount() - 1);
        player.swingMainHand();
        player.getWorld().playSound(clicked.getLocation(), Sound.ITEM_BONE_MEAL_USE, 1.0f, 1.2f);
    }

    /** 20% шанс конфетки с любого убитого игроком моба (+ бонусы от веток дерева прокачки мечей). */
    @EventHandler(ignoreCancelled = true)
    public void onMobDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        double chance = 0.20 + plugin.saberProgression().candyDropBonus(killer);
        if (Math.random() >= chance) return;
        event.getDrops().add(makeCandy());
    }
}
