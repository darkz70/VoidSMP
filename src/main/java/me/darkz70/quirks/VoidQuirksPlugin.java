package me.darkz70.quirks;

import me.darkz70.quirks.command.GaidCommand;
import me.darkz70.quirks.command.IventCommand;
import me.darkz70.quirks.command.MagicCommand;
import me.darkz70.quirks.command.QuirkCommand;
import me.darkz70.quirks.listener.AmphibianListener;
import me.darkz70.quirks.magic.MagicListener;
import me.darkz70.quirks.magic.MagicSystem;
import me.darkz70.quirks.magic.MagicTask;
import me.darkz70.quirks.mechanic.BrewTree;
import me.darkz70.quirks.listener.PotionListener;
import me.darkz70.quirks.listener.AxeListener;
import me.darkz70.quirks.listener.BedrockListener;
import me.darkz70.quirks.listener.CatListener;
import me.darkz70.quirks.listener.CraftListener;
import me.darkz70.quirks.listener.EngineerListener;
import me.darkz70.quirks.listener.FarmerListener;
import me.darkz70.quirks.listener.SculkListener;
import me.darkz70.quirks.listener.SessionListener;
import me.darkz70.quirks.listener.SleepLockListener;
import me.darkz70.quirks.listener.SpiderListener;
import me.darkz70.quirks.listener.SeanListener;
import me.darkz70.quirks.listener.ZayceRodListener;
import me.darkz70.quirks.mechanic.BedrockLogic;
import me.darkz70.quirks.task.DemonWatcherTask;
import me.darkz70.quirks.task.EffectsTask;
import me.darkz70.quirks.task.WebPhysicsTask;
import me.darkz70.quirks.util.MaterialLists;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class VoidQuirksPlugin extends JavaPlugin {

    private QuirkStorage storage;
    private QuirkManager quirkManager;
    private MagicSystem magic;
    private me.darkz70.quirks.command.GaidMenus gaidMenus;
    private me.darkz70.quirks.command.AdminMenu adminMenu;
    private me.darkz70.quirks.labyrinth.LabyrinthManager labyrinth;
    private me.darkz70.quirks.arena.ArenaManager arena;
    private me.darkz70.quirks.nickname.NicknameManager nicknames;
    private me.darkz70.quirks.lore.LoreTabManager loreTab;
    private me.darkz70.quirks.mechanic.customblock.CustomBlockService customBlocks;
    private me.darkz70.quirks.mechanic.SculkDomeManager domes;
    private me.darkz70.quirks.mechanic.RelicBlocks relicBlocks;
    private me.darkz70.quirks.arcana.ArcanaSystem arcana;
    private me.darkz70.quirks.boss.BossManager bossManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        installSculkDatapack();
        me.darkz70.quirks.mechanic.ResourcePackServer.init(this); // авто-раздача ресурспака игрокам (с правильным sha1)
        Keys.init(this);
        MaterialLists.load(getConfig(), getLogger());
        Msg.init(this);
        BedrockLogic.init(this);

        storage = new QuirkStorage(this);
        storage.load();
        quirkManager = new QuirkManager(this, storage);
        magic = new MagicSystem(this);
        arcana = new me.darkz70.quirks.arcana.ArcanaSystem(this); // #99: НОВАЯ магия (12 стихий, причуда MAGE)
        // #99: АдминПро теперь снимает кулдауны не только у заклинаний/зелий/вещей,
        // но и у ВСЕХ способностей причуд, идущих через общий ScanUtil.tryUse/remaining.
        me.darkz70.quirks.util.ScanUtil.setAdminProCheck(id -> magic.cooldownsOff(id));
        labyrinth = new me.darkz70.quirks.labyrinth.LabyrinthManager(this);
        labyrinth.loadIfExists();
        arena = new me.darkz70.quirks.arena.ArenaManager(this);
        arena.loadIfExists();
        nicknames = new me.darkz70.quirks.nickname.NicknameManager(this);
        Bukkit.getPluginManager().registerEvents(nicknames, this);
        loreTab = new me.darkz70.quirks.lore.LoreTabManager(this);
        customBlocks = new me.darkz70.quirks.mechanic.customblock.CustomBlockService(this);
        domes = new me.darkz70.quirks.mechanic.SculkDomeManager(this);
        domes.loadIfExists();
        domes.startWarding();
        relicBlocks = new me.darkz70.quirks.mechanic.RelicBlocks(this);
        relicBlocks.loadIfExists();
        relicBlocks.pruneMissing();

        gaidMenus = new me.darkz70.quirks.command.GaidMenus(this);
        adminMenu = new me.darkz70.quirks.command.AdminMenu(this);
        Bukkit.getPluginManager().registerEvents(gaidMenus, this);
        Bukkit.getPluginManager().registerEvents(adminMenu, this);

        Bukkit.getPluginManager().registerEvents(new EngineerListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new BedrockListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AxeListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SculkListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SessionListener(this), this);
        sleepLock = new SleepLockListener(this);
        Bukkit.getPluginManager().registerEvents(sleepLock, this);
        Bukkit.getPluginManager().registerEvents(new me.darkz70.quirks.listener.SoulShardListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CraftListener(this), this);
        Bukkit.getPluginManager().registerEvents(new FarmerListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AmphibianListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SpiderListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SeanListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ZayceRodListener(this), this);
        Bukkit.getPluginManager().registerEvents(new me.darkz70.quirks.listener.ScientistListener(this), this);
        // приватность: прячет ники из подсказки сервер-листа (см. config.yml: server-list-ping)
        Bukkit.getPluginManager().registerEvents(new me.darkz70.quirks.listener.ServerListPingListener(this), this);
        CraftListener.registerRecipes(this);
        BrewTree.registerBrewing(this);

        MagicListener magicListener = new MagicListener(this);
        Bukkit.getPluginManager().registerEvents(magicListener, this);
        Bukkit.getPluginManager().registerEvents(new me.darkz70.quirks.arcana.ArcanaListener(this), this); // #99: Аркана
        me.darkz70.quirks.arcana.ArcanaMigration arcanaMigration = new me.darkz70.quirks.arcana.ArcanaMigration(this);
        Bukkit.getPluginManager().registerEvents(arcanaMigration, this); // автозамена старых фолиантов на новые (без причуды)
        arcanaMigration.migrateOnline();
        Bukkit.getPluginManager().registerEvents(new PotionListener(this), this);
        // базовое "поколение" новых жителей-зайцекролов — настраиваемое (раньше было
        // зашито как 60 навсегда, см. ZayceKrol.residentBaseGen), подтягиваем из config.yml
        me.darkz70.quirks.mob.ZayceKrol.setBaseGen(getConfig().getInt("zaycekrol.base-gen", 60));
        zayceTask = new me.darkz70.quirks.task.ZayceKrolTask(this);
        hellImps = new me.darkz70.quirks.task.HellImpManager(this); // «чертики» — /quirk imp (регистрируется сам)
        tabHide = new me.darkz70.quirks.mechanic.TabHideManager(this); // /quirk tab hide|show — регистрируется сам
        Bukkit.getPluginManager().registerEvents(new me.darkz70.quirks.listener.ZayceKrolListener(this), this);
        politics = new me.darkz70.quirks.mechanic.PoliticsStore(this);
        gaipolitics = new me.darkz70.quirks.command.PoliticsMenu(this);
        gaidFx = new me.darkz70.quirks.command.GaidFx(this);
        mageMenu = new me.darkz70.quirks.command.MageMenu(this); // причуда «Маг»: меню выбора стихии
        new me.darkz70.quirks.listener.AbilityMenus(this);
        zayceMobMenu = new me.darkz70.quirks.command.ZayceMobMenu(this);
        zayceCommandMenu = new me.darkz70.quirks.command.ZayceCommandMenu(this); // Shift+ПКМ: команды атаки по фракциям
        toggleMenu = new me.darkz70.quirks.command.ToggleMenu(this);
        Bukkit.getPluginManager().registerEvents(toggleMenu, this);
        sabers = new me.darkz70.quirks.mechanic.SaberSystem(this); // световые мечи (регистрируется сам)
        saberProgression = new me.darkz70.quirks.mechanic.SaberProgression(this, sabers); // дерево прокачки мечей (Q/Shift+Q)
        sculkLeader = new me.darkz70.quirks.listener.SculkLeaderListener(this);
        Bukkit.getPluginManager().registerEvents(sculkLeader, this);
        new me.darkz70.quirks.listener.XyzPossessionListener(this); // причуда XYZ: ОП вселяется в мобов
        new me.darkz70.quirks.listener.MagicDeathListener(this); // смерть от ОПа = "магия"
        new me.darkz70.quirks.task.SuperCarrotTask().runTaskTimer(this, 20L, 20L); // супер-морковь
        new me.darkz70.quirks.listener.SculkWoodListener(this); // скалк-древесина (настоящий новый блок)
        new me.darkz70.quirks.listener.SculkSensorBoostListener(this); // скалк-древесина усиливает сенсоры рядом
        new me.darkz70.quirks.listener.WardenSculkImmunityListener(this); // вардены не трогают скалк 2+ ур.
        new me.darkz70.quirks.listener.CopperGolemListener(this); // инженер: прошивка медных големов (2+ ур.)
        new me.darkz70.quirks.listener.RelicListener(this); // реликвии #98: обложка/блок пустоты/ядро/призма
        new me.darkz70.quirks.task.RelicTask(this).runTaskTimer(this, 20L, 20L); // периодика реликвий + яйцо дракона
        new me.darkz70.quirks.listener.MaceListener(this); // #99: кулдаун булавы + Nevergate's Mace
        new me.darkz70.quirks.mechanic.LoupeSystem(this); // лупа/супер лупа: история взаимодействий с блоком
        new me.darkz70.quirks.mechanic.DemonAzartaSystem(this); // причуда «Демон Азарта»: Око Азарта, контракты, остановка времени
        // Item 19: испытание 9 демонов-грехов (Ашер/Аномия/Гулла/Рагиэль/Мамон/Эрис/Стагнис/Люцифер/Морте)
        bossManager = new me.darkz70.quirks.boss.BossManager(this);
        new me.darkz70.quirks.boss.BossTask(bossManager).runTaskTimer(this, 60L, 20L);
        // Кастомный риг демона (Item 19) тикается чаще способностей — поворот/покачивание/пульс
        Bukkit.getScheduler().runTaskTimer(this, bossManager::tickVisuals, 60L, 2L);
        // Item 19: если на сервере стоит ProtocolLib (мягкая зависимость, см. plugin.yml) —
        // прячем реальный тип моба-носителя демонов от F3+F6 "Targeted Entity". Без
        // ProtocolLib просто не активируется, остальное работает как обычно.
        if (Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            me.darkz70.quirks.boss.BossDisguise.register(this, bossManager);
        } else {
            getLogger().info("ProtocolLib не найден — тип моба-носителя демонов не маскируется в F3"
                    + " (это опциональная строка \"Targeted Entity\", по умолчанию выключена у игрока).");
        }
        {
            me.darkz70.quirks.boss.BossDemonCommand bossCmd = new me.darkz70.quirks.boss.BossDemonCommand(this, bossManager);
            PluginCommand bossDemon = getCommand("bossdemon");
            if (bossDemon != null) {
                bossDemon.setExecutor(bossCmd);
                bossDemon.setTabCompleter(bossCmd);
            }
        }
        me.darkz70.quirks.command.DecoyCommand[] decoys = {
            new me.darkz70.quirks.command.DecoyCommand(0), new me.darkz70.quirks.command.DecoyCommand(1),
            new me.darkz70.quirks.command.DecoyCommand(2), new me.darkz70.quirks.command.DecoyCommand(3),
            new me.darkz70.quirks.command.DecoyCommand(4)};
        String[] decoyNames = {"voidticker", "soulweather", "effigylog", "hermitgram", "stardustindex"};
        for (int i = 0; i < decoyNames.length; i++) {
            org.bukkit.command.PluginCommand dc = getCommand(decoyNames[i]);
            if (dc != null) dc.setExecutor(decoys[i]);
        }

        QuirkCommand command = new QuirkCommand(this);
        PluginCommand quirk = getCommand("quirk");
        if (quirk != null) {
            quirk.setExecutor(command);
            quirk.setTabCompleter(command);
        }

        MagicCommand magicCommand = new MagicCommand(this, magicListener);
        PluginCommand magicCmd = getCommand("magic");
        if (magicCmd != null) {
            magicCmd.setExecutor(magicCommand);
            magicCmd.setTabCompleter(magicCommand);
        }

        var zaykCmd = getCommand("zayk");
        if (zaykCmd != null) zaykCmd.setExecutor(new me.darkz70.quirks.command.ZaykMenu(this));

        GaidCommand gaidCommand = new GaidCommand(this);
        PluginCommand gaid = getCommand("gaid");
        if (gaid != null) {
            gaid.setExecutor(gaidCommand);
            gaid.setTabCompleter(gaidCommand);
        }

        PluginCommand mage = getCommand("mage");
        if (mage != null) {
            mage.setExecutor(new me.darkz70.quirks.command.MageCommand(this));
        }

        IventCommand iventCommand = new IventCommand(this);
        PluginCommand ivent = getCommand("ivent");
        if (ivent != null) {
            ivent.setExecutor(iventCommand);
            ivent.setTabCompleter(iventCommand);
        }

        int interval = Math.max(20, getConfig().getInt("tasks.effects-interval-ticks", 40));
        new EffectsTask(this).runTaskTimer(this, interval, interval);
        new WebPhysicsTask(this).runTaskTimer(this, 1L, 1L);
        new MagicTask(this).runTaskTimer(this, 20L, 20L);
        new me.darkz70.quirks.arcana.ArcanaTask(this).runTaskTimer(this, 20L, 20L); // #99: Аркана — реген маны/actionbar
        // Демон азарта: тик каждые полсекунды (картинка силуэтов); появление — раз в
        // demon.interval-minutes из конфига (5/10/15/20/30/60 мин)
        demonWatcher = new DemonWatcherTask(this);
        demonWatcher.runTaskTimer(this, 40L, 10L);
        // Глобальные режимы неба (9 глаз / красное небо) — тик раз в 3 сек на игрока
        skyEffects = new me.darkz70.quirks.task.SkyEffectsTask(this);
        skyEffects.runTaskTimer(this, 40L, 60L);
        zayceTask.runTaskTimer(this, 200L, 200L);
        // косметические трейлы частиц — тикает каждый игровой тик и сама решает, когда
        // спавнить, по живому значению particle-trails.interval-ticks (#1: настройка
        // частоты/количества/аудитории — не хардкод, см. ParticleTrailTask)
        new me.darkz70.quirks.task.ParticleTrailTask(this).runTaskTimer(this, 6L, 1L);

        long autosave = Math.max(1, getConfig().getLong("tasks.autosave-minutes", 5)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, storage::save, autosave, autosave);

        getLogger().info("VoidQuirks включён. Причуд в базе: " + storage.all().size());
    }

    @Override
    public void onDisable() {
        if (storage != null) storage.save();
        if (skyEffects != null) skyEffects.shutdown();
    }

    /**
     * Ставит в каждый загруженный мир датапак с нашими кастомными биомами
     * (voidquirks:sculk_island, voidquirks:sculk_citadel, voidquirks:zaykrol_grove —
     * Зароликобиом), если их там ещё нет. Биомы — это worldgen-реестр: он грузится
     * ТОЛЬКО при старте сервера, поэтому /reload тут не поможет — после первой
     * установки (или после добавления нового биома в более новой версии плагина)
     * нужен ПОЛНЫЙ РЕСТАРТ.
     */
    private void installSculkDatapack() {
        String[] files = {
            "sculk_datapack/pack.mcmeta",
            "sculk_datapack/data/voidquirks/worldgen/biome/sculk_island.json",
            "sculk_datapack/data/voidquirks/worldgen/biome/sculk_citadel.json",
            "sculk_datapack/data/voidquirks/worldgen/biome/zaykrol_grove.json"
        };
        boolean installedNew = false;
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            java.io.File dpRoot = new java.io.File(world.getWorldFolder(), "datapacks/voidquirks_sculk");
            // ВАЖНО: раньше тут была проверка "если pack.mcmeta уже есть — пропустить весь мир",
            // из-за чего НОВЫЕ файлы (например, новый биом), добавленные в более позднюю версию
            // плагина, никогда не докопировались на уже установленный датапак. Теперь копируем
            // файл за файлом и считаем "новым" только то, чего раньше не было на диске.
            for (String res : files) {
                String relative = res.substring("sculk_datapack/".length());
                java.io.File dest = new java.io.File(dpRoot, relative);
                boolean alreadyThere = dest.exists();
                try {
                    dest.getParentFile().mkdirs();
                    try (var in = getResource(res)) {
                        if (in == null) {
                            getLogger().warning("Не нашёл ресурс датапака в jar: " + res);
                            continue;
                        }
                        java.nio.file.Files.copy(in, dest.toPath(),
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                    if (!alreadyThere) installedNew = true;
                } catch (java.io.IOException e) {
                    getLogger().warning("Не смог установить датапак скалк-биома в " + world.getName() + ": "
                            + e.getMessage());
                }
            }
        }
        if (installedNew) {
            getLogger().warning("===========================================================");
            getLogger().warning("Установлен датапак скалкового биома (voidquirks:sculk_island).");
            getLogger().warning("Миры НЕ подхватят новый биом без перезапуска — это ограничение");
            getLogger().warning("самого Minecraft (worldgen-реестры грузятся только при старте).");
            getLogger().warning("СДЕЛАЙ ПОЛНЫЙ РЕСТАРТ СЕРВЕРА (не /reload), иначе остров");
            getLogger().warning("будет строиться без спец-окраски травы/тумана.");
            getLogger().warning("===========================================================");
        }
    }

    /** Перечитать config.yml (команда /quirk reload). */
    public void reloadPluginConfig() {
        reloadConfig();
        MaterialLists.load(getConfig(), getLogger());
        Msg.init(this);
        if (magic != null) magic.reloadMults();
    }

    public me.darkz70.quirks.command.GaidMenus gaidMenus() {
        return gaidMenus;
    }

    private me.darkz70.quirks.task.ZayceKrolTask zayceTask;
    private me.darkz70.quirks.task.HellImpManager hellImps;
    private me.darkz70.quirks.command.ToggleMenu toggleMenu;
    private me.darkz70.quirks.mechanic.SaberSystem sabers;
    private me.darkz70.quirks.mechanic.SaberProgression saberProgression;
    private me.darkz70.quirks.listener.SculkLeaderListener sculkLeader;
    private me.darkz70.quirks.mechanic.PoliticsStore politics;
    private me.darkz70.quirks.command.PoliticsMenu gaipolitics;
    private me.darkz70.quirks.command.GaidFx gaidFx;
    private me.darkz70.quirks.command.ZayceMobMenu zayceMobMenu;
    private me.darkz70.quirks.command.ZayceCommandMenu zayceCommandMenu;
    private DemonWatcherTask demonWatcher;
    private me.darkz70.quirks.command.MageMenu mageMenu;
    private me.darkz70.quirks.task.SkyEffectsTask skyEffects;
    private SleepLockListener sleepLock;
    private me.darkz70.quirks.mechanic.TabHideManager tabHide;

    public me.darkz70.quirks.mechanic.TabHideManager tabHide() {
        return tabHide;
    }

    public me.darkz70.quirks.command.MageMenu mageMenu() {
        return mageMenu;
    }

    public me.darkz70.quirks.task.SkyEffectsTask skyEffects() {
        return skyEffects;
    }

    public SleepLockListener sleepLock() {
        return sleepLock;
    }

    public DemonWatcherTask demonWatcher() {
        return demonWatcher;
    }

    public me.darkz70.quirks.mechanic.PoliticsStore politics() {
        return politics;
    }

    public me.darkz70.quirks.command.PoliticsMenu gaipolitics() {
        return gaipolitics;
    }

    public me.darkz70.quirks.command.GaidFx gaidFx() {
        return gaidFx;
    }

    public me.darkz70.quirks.command.ZayceMobMenu zayceMobMenu() {
        return zayceMobMenu;
    }

    public me.darkz70.quirks.command.ZayceCommandMenu zayceCommandMenu() {
        return zayceCommandMenu;
    }

    public me.darkz70.quirks.mechanic.SaberSystem sabers() { return sabers; }
    public me.darkz70.quirks.mechanic.SaberProgression saberProgression() { return saberProgression; }

    public me.darkz70.quirks.command.ToggleMenu toggleMenu() {
        return toggleMenu;
    }

    public me.darkz70.quirks.listener.SculkLeaderListener sculkLeader() {
        return sculkLeader;
    }

    public me.darkz70.quirks.task.ZayceKrolTask zayceTask() {
        return zayceTask;
    }

    public me.darkz70.quirks.task.HellImpManager hellImps() {
        return hellImps;
    }

    public MagicSystem magic() {
        return magic;
    }

    public me.darkz70.quirks.arcana.ArcanaSystem arcana() {
        return arcana;
    }

    public QuirkStorage storage() {
        return storage;
    }

    public QuirkManager quirks() {
        return quirkManager;
    }

    public me.darkz70.quirks.labyrinth.LabyrinthManager labyrinth() {
        return labyrinth;
    }

    public me.darkz70.quirks.arena.ArenaManager arena() {
        return arena;
    }

    public me.darkz70.quirks.nickname.NicknameManager nicknames() {
        return nicknames;
    }

    public me.darkz70.quirks.lore.LoreTabManager loreTab() {
        return loreTab;
    }

    public me.darkz70.quirks.mechanic.SculkDomeManager domes() {
        return domes;
    }

    public me.darkz70.quirks.boss.BossManager bossManager() {
        return bossManager;
    }

    public me.darkz70.quirks.mechanic.RelicBlocks relicBlocks() {
        return relicBlocks;
    }

    public me.darkz70.quirks.mechanic.customblock.CustomBlockService customBlocks() {
        return customBlocks;
    }

    /** Отправить оповещение с учётом личного тумблера /quirk notify. */
    public void notify(org.bukkit.entity.Player player, String path, String... repl) {
        PlayerData data = storage.get(player.getUniqueId());
        if (data != null && !data.notifications()) return;
        Msg.send(player, path, repl);
    }

    /** То же самое, но в action bar. */
    public void notifyBar(org.bukkit.entity.Player player, String path, String... repl) {
        PlayerData data = storage.get(player.getUniqueId());
        if (data != null && !data.notifications()) return;
        player.sendActionBar(Msg.comp(path, repl));
    }
}
