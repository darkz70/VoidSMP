package me.darkz70.quirks.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.util.Msg;
import me.darkz70.quirks.util.Perms;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * /bossdemon — управление испытанием 9 демонов (Item 19). Только для админов:
 *   /bossdemon list                    — список демонов и текущий порядок раунда
 *   /bossdemon spawn <id>              — призвать одного демона в точке игрока (без очереди)
 *   /bossdemon sequence start          — начать полный прогон 9 раундов по порядку
 *   /bossdemon sequence next           — принудительно перейти к следующему раунду
 *   /bossdemon sequence stop           — остановить прогон (текущий босс остаётся)
 *   /bossdemon order <7 id без lucifer/morte> — переопределить порядок первых семи демонов
 *   /bossdemon kill                    — снять всех активных демонов (аварийная очистка)
 *   /bossdemon rigoffset [число]       — правка вертикального смещения кастомного рига
 *                                         на лету (без рестарта/пересборки), сохраняется
 *                                         в config.yml (bossdemon.rig-y-offset)
 */
public final class BossDemonCommand implements CommandExecutor, TabCompleter {

    private final VoidQuirksPlugin plugin;
    private final BossManager manager;

    public BossDemonCommand(VoidQuirksPlugin plugin, BossManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                              @NotNull String label, @NotNull String[] args) {
        if (!Perms.isAdmin(sender)) {
            Msg.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                sender.sendMessage(Msg.color("&4Демоны (порядок раунда):"));
                List<BossKind> seq = manager.sequence();
                for (int i = 0; i < seq.size(); i++) {
                    BossKind k = seq.get(i);
                    boolean hasLoc = manager.spawns().ownSpawn(k) != null;
                    sender.sendMessage(Msg.color("&7" + (i + 1) + ". &f" + k.id + " &8— &c" + k.fullName()
                            + (hasLoc ? " &a[точка задана]" : "")));
                }
                boolean seqFallback = manager.spawns().sequenceFallback() != null;
                sender.sendMessage(Msg.color("&8Общая запасная точка «sequence»: " + (seqFallback ? "&aзадана" : "&7не задана")));
            }
            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Msg.color("&cТолько из игры."));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Msg.color("&cУкажи id демона: " + idList()));
                    return true;
                }
                BossKind kind = BossKind.byId(args[1]);
                if (kind == null) {
                    sender.sendMessage(Msg.color("&cНеизвестный демон. Доступные: " + idList()));
                    return true;
                }
                var loc = manager.resolveSpawn(kind, player.getLocation());
                manager.spawn(kind, loc);
                sender.sendMessage(Msg.color("&4" + kind.fullName() + " &7призван"
                        + (manager.spawns().ownSpawn(kind) != null ? " &8(своя сохранённая точка)" : "") + "."));
            }
            case "sequence" -> handleSequence(sender, args);
            case "order" -> handleOrder(sender, args);
            case "setloc" -> handleSetLoc(sender, args);
            case "kill" -> {
                manager.forceKillAll();
                sender.sendMessage(Msg.color("&7Все активные демоны сняты."));
            }
            case "rigoffset" -> handleRigOffset(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleSequence(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Msg.color("&cУкажи: start|stop|next"));
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Msg.color("&cТолько из игры."));
                    return;
                }
                manager.startSequence(player.getLocation());
                sender.sendMessage(Msg.color("&4Испытание 9 демонов начато."));
            }
            case "stop" -> {
                manager.stopSequence();
                sender.sendMessage(Msg.color("&7Прогон остановлен (текущий демон остаётся на арене)."));
            }
            case "next" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Msg.color("&cТолько из игры."));
                    return;
                }
                if (!manager.isSequenceRunning()) {
                    sender.sendMessage(Msg.color("&cПрогон не запущен — сначала /bossdemon sequence start"));
                    return;
                }
                manager.advanceSequence(player.getLocation());
            }
            default -> sender.sendMessage(Msg.color("&cУкажи: start|stop|next"));
        }
    }

    private void handleSetLoc(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Msg.color("&cТолько из игры."));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Msg.color("&cУкажи: /bossdemon setloc <id|sequence> — встанет точка там, где ты стоишь."));
            return;
        }
        if (args[1].equalsIgnoreCase("sequence")) {
            manager.spawns().setSequenceFallback(player.getLocation());
            sender.sendMessage(Msg.color("&aОбщая запасная точка «sequence» сохранена здесь."));
            return;
        }
        BossKind kind = BossKind.byId(args[1]);
        if (kind == null) {
            sender.sendMessage(Msg.color("&cНеизвестный id: " + args[1] + ". Доступные: " + idList() + ", sequence"));
            return;
        }
        manager.spawns().setSpawn(kind, player.getLocation());
        sender.sendMessage(Msg.color("&aТочка призыва для " + kind.fullName() + " &aсохранена здесь."));
    }

    private void handleOrder(CommandSender sender, String[] args) {
        if (args.length != 8) {
            sender.sendMessage(Msg.color("&cНужно ровно 7 id (без lucifer и morte — они всегда предпоследний/последний)."));
            sender.sendMessage(Msg.color("&7Доступные: " + idList()));
            return;
        }
        List<BossKind> firstSeven = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            BossKind kind = BossKind.byId(args[i]);
            if (kind == null) {
                sender.sendMessage(Msg.color("&cНеизвестный id: " + args[i]));
                return;
            }
            firstSeven.add(kind);
        }
        if (!manager.setCustomOrder(firstSeven)) {
            sender.sendMessage(Msg.color("&cНужно 7 РАЗНЫХ демонов, кроме lucifer и morte."));
            return;
        }
        sender.sendMessage(Msg.color("&aПорядок обновлён. Люцифер — 8-й, Морте — 9-й (финал)."));
    }

    /** /bossdemon rigoffset [число] — без аргумента показывает текущее значение, с аргументом — правит и сохраняет. */
    private void handleRigOffset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Msg.color("&eТекущее смещение рига по Y: &f" + manager.rigYOffset()
                    + " &7(задать: /bossdemon rigoffset <число>, например -1.2)"));
            return;
        }
        float value;
        try {
            value = Float.parseFloat(args[1].replace(',', '.'));
        } catch (NumberFormatException ex) {
            sender.sendMessage(Msg.color("&cУкажи число, например: /bossdemon rigoffset -1.2"));
            return;
        }
        manager.setRigYOffset(value);
        sender.sendMessage(Msg.color("&aСмещение рига по Y установлено: &f" + value
                + " &7— применится сразу ко всем активным демонам (видно в течение ~2 тиков)."));
    }

    private String idList() {
        return java.util.Arrays.stream(BossKind.values()).map(k -> k.id).collect(Collectors.joining(", "));
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Msg.color("&4/bossdemon list &7— список демонов, порядок и заданные точки"));
        sender.sendMessage(Msg.color("&4/bossdemon setloc <id|sequence> &7— сохранить точку призыва там, где стоишь"));
        sender.sendMessage(Msg.color("&4/bossdemon spawn <id> &7— призвать демона (в сохранённой точке, иначе — у себя)"));
        sender.sendMessage(Msg.color("&4/bossdemon sequence start|stop|next &7— управление прогоном из 9 раундов"));
        sender.sendMessage(Msg.color("&4/bossdemon order <7 id> &7— порядок первых семи (Люцифер/Морте фиксированы)"));
        sender.sendMessage(Msg.color("&4/bossdemon kill &7— снять всех активных демонов"));
        sender.sendMessage(Msg.color("&4/bossdemon rigoffset [число] &7— правка высоты кастомного рига на лету"));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                       @NotNull String alias, @NotNull String[] args) {
        if (!Perms.isAdmin(sender)) return List.of();
        if (args.length == 1) {
            return filter(List.of("list", "spawn", "sequence", "order", "setloc", "kill", "rigoffset"), args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("spawn") || args[0].equalsIgnoreCase("setloc"))) {
            List<String> ids = new ArrayList<>(java.util.Arrays.stream(BossKind.values()).map(k -> k.id).toList());
            if (args[0].equalsIgnoreCase("setloc")) ids.add("sequence");
            return filter(ids, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("sequence")) {
            return filter(List.of("start", "stop", "next"), args[1]);
        }
        if (args[0].equalsIgnoreCase("order") && args.length >= 2) {
            return filter(java.util.Arrays.stream(BossKind.values())
                    .filter(k -> k != BossKind.LUCIFER && k != BossKind.MORTE)
                    .map(k -> k.id).toList(), args[args.length - 1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
    }
}
