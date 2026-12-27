package me.darkz70.quirks.listener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mechanic.RelicItems;
import me.darkz70.quirks.util.Msg;
import me.darkz70.quirks.util.ScanUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

/**
 * #99: регулируемый кулдаун булавы (в секундах, задаётся админом) + реликвия
 * «Nevergate's Mace» (урон ×5, тряска экрана, пропадающие блоки у удара) и её
 * одноразовый двойник «nevergate's mace» (маленькая буква — исчезает после удара).
 * АдминПро снимает и кулдаун булавы, и реликвии не касается (у реликвий своего
 * кулдауна нет — они просто бьют всегда сильнее).
 */
public final class MaceListener implements Listener {

    private static final String CD_KEY = "mace-attack";
    private static final String CD_MSG_KEY = "mace-attack-msg";

    /**
     * #18i: жертва -> момент последнего удара любой из версий «Булавы из Невергейта»
     * (обычная реликвия ИЛИ одноразовый двойник). Используется {@link MagicDeathListener},
     * чтобы при смерти ВСЕГДА показать единое сообщение про булаву — вне зависимости от
     * того, кто бил (даже если бил ОП, обычно скрываемый как «магия»).
     */
    private static final Map<UUID, Long> MACE_HIT = new HashMap<>();
    private static final long MACE_DEATH_WINDOW_MS = 5_000;

    /** true — жертва недавно получила удар «Булавой из Невергейта» (любой версии). */
    public static boolean recentlyHitByMace(UUID victimId) {
        Long until = MACE_HIT.get(victimId);
        return until != null && System.currentTimeMillis() <= until;
    }

    private final VoidQuirksPlugin plugin;

    public MaceListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMaceHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        ItemStack weapon = player.getInventory().getItemInMainHand();
        if (weapon.getType() != Material.MACE) return;

        double cdSeconds = plugin.getConfig().getDouble("mace.cooldown-seconds", 0.0);
        if (cdSeconds > 0) {
            long cdMs = Math.round(cdSeconds * 1000.0);
            if (!ScanUtil.tryUse(player.getUniqueId(), CD_KEY, cdMs)) {
                event.setCancelled(true);
                long remaining = ScanUtil.remaining(player.getUniqueId(), CD_KEY, cdMs);
                if (ScanUtil.tryUse(player.getUniqueId(), CD_MSG_KEY, 500)) {
                    player.sendActionBar(Msg.color("&cБулава перезаряжается: &f"
                            + formatSeconds(remaining) + "с"));
                }
                return;
            }
        }

        boolean once = RelicItems.isNevergateMaceOnce(weapon);
        if (!once && !RelicItems.isNevergateMace(weapon)) return;

        event.setDamage(event.getDamage() * 5.0);
        if (event.getEntity() instanceof Player victim) {
            MACE_HIT.put(victim.getUniqueId(), System.currentTimeMillis() + MACE_DEATH_WINDOW_MS);
        }
        Location hit = event.getEntity().getLocation();
        shakeScreens(hit, 50);
        // #5: цель — 5..15 блоков за удар (было фактически 2-5 в разрежённой местности,
        // хотя диапазон броска уже был 3-15 — узкое кольцо r=3 вокруг цели в воздухе/
        // над пустотой часто просто не содержало столько СПЛОШНЫХ блоков-кандидатов;
        // vanishBlocks теперь сам расширяет радиус поиска, пока не наберёт нужное число)
        vanishBlocks(hit, ThreadLocalRandom.current().nextInt(5, 16)); // 5..15 включительно

        if (once) {
            Bukkit.getScheduler().runTask(plugin, () -> consumeMainHand(player));
        }
    }

    private static String formatSeconds(long ms) {
        double s = ms / 1000.0;
        return s == Math.floor(s) ? String.valueOf((long) s) : String.format("%.1f", s);
    }

    private void shakeScreens(Location center, double radius) {
        World world = center.getWorld();
        if (world == null) return;
        double r2 = radius * radius;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= r2) {
                p.playHurtAnimation(180f);
            }
        }
    }

    /**
     * #5: ищет сплошные ломаемые блоки вокруг удара и уничтожает ровно {@code count}
     * из них (5..15 по заданию). Радиус поиска растёт (3 → 4 → 5 → 6), пока кандидатов
     * не наберётся достаточно — раньше фиксированный r=3 в воздухе/над пустотой часто
     * давал слишком мало сплошных блоков, и удар реально ломал только 2-5 штук вместо
     * задуманных до 15.
     */
    private void vanishBlocks(Location center, int count) {
        World world = center.getWorld();
        if (world == null) return;
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        List<Block> candidates = new ArrayList<>();
        java.util.Set<Block> seen = new java.util.HashSet<>();
        for (int r = 3; r <= 6 && candidates.size() < count; r++) {
            candidates.clear();
            seen.clear();
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        Block block = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                        if (seen.add(block) && canErase(block)) candidates.add(block);
                    }
                }
            }
        }
        Collections.shuffle(candidates);
        int n = Math.min(count, candidates.size());
        for (int i = 0; i < n; i++) {
            Block block = candidates.get(i);
            Location center3 = block.getLocation().add(0.5, 0.5, 0.5);
            // больше камня/разрушения на удар: осколки блока (его реальная текстура) +
            // облако пыли + взрыв-вспышка, не только голая анимация EXPLOSION
            world.spawnParticle(Particle.BLOCK, center3, 18, 0.35, 0.35, 0.35, 0, block.getBlockData());
            world.spawnParticle(Particle.EXPLOSION, center3, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.SMOKE, center3, 6, 0.3, 0.3, 0.3, 0.02);
            block.setType(Material.AIR);
        }
        if (n > 0) {
            world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.2f, 0.6f);
            world.playSound(center, Sound.BLOCK_STONE_BREAK, SoundCategory.PLAYERS, 1.4f, 0.8f);
            world.playSound(center, Sound.BLOCK_GRAVEL_BREAK, SoundCategory.PLAYERS, 1.0f, 0.9f);
        }
    }

    private static boolean canErase(Block block) {
        Material type = block.getType();
        if (type.isAir()) return false;
        return switch (type) {
            case BEDROCK, BARRIER, COMMAND_BLOCK, CHAIN_COMMAND_BLOCK, REPEATING_COMMAND_BLOCK,
                 STRUCTURE_BLOCK, STRUCTURE_VOID, WATER, LAVA, END_PORTAL, END_PORTAL_FRAME,
                 END_GATEWAY, SPAWNER, JIGSAW -> false;
            default -> type.isSolid();
        };
    }

    private void consumeMainHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.MACE) return;
        if (hand.getAmount() <= 1) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        } else {
            hand.setAmount(hand.getAmount() - 1);
        }
        player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 0.6f, 1.4f);
    }
}
