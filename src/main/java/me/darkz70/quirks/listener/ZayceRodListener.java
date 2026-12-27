package me.darkz70.quirks.listener;

import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.ZayceKrol;
import me.darkz70.quirks.mob.ZayceRod;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.event.block.Action;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * «Удочка зайцекролов» (см. {@link ZayceRod}, выдаётся через
 * {@code /quirk zayce ydochka <количество> <тип>}): правый клик — хоть в воде, хоть на
 * суше — сразу призывает рядом с игроком заданное количество зайцекролов заданной роли,
 * после чего удочка ломается (одноразовая).
 */
public final class ZayceRodListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public ZayceRodListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return; // не дублируем на офф-руку
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack rod = player.getInventory().getItemInMainHand();
        if (!ZayceRod.isRod(rod)) return;
        ZayceKrol.Role role = ZayceRod.roleOf(rod);
        if (role == null) return;
        int count = Math.max(1, ZayceRod.countOf(rod));

        event.setCancelled(true); // не даём закинуть обычный крючок

        for (int i = 0; i < count; i++) {
            plugin.zayceTask().spawnOne(player.getLocation(), role);
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_RABBIT_AMBIENT, 1f, 1f);
        player.getWorld().spawnParticle(Particle.SPLASH, player.getLocation(), 24, 0.5, 0.3, 0.5, 0.05);

        // одноразовая — ломается после первого же использования
        player.getInventory().setItemInMainHand(new ItemStack(org.bukkit.Material.AIR));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);

        Msg.send(player, "zayce-rod-caught", "%role%", role.display, "%count%", String.valueOf(count));
    }
}
