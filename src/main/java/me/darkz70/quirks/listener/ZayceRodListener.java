package me.darkz70.quirks.listener;

import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.mob.ZayceKrol;
import me.darkz70.quirks.mob.ZayceRod;
import me.darkz70.quirks.util.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * «Удочка зайцекролов» (см. {@link ZayceRod}, выдаётся через
 * {@code /quirk zayce ydochka <количество> <тип>}): при поклёвке вместо обычной рыбы/хлама
 * рядом с игроком появляется зайцекрол заданной роли, удочка расходует один заряд.
 */
public final class ZayceRodListener implements Listener {

    private final VoidQuirksPlugin plugin;

    public ZayceRodListener(VoidQuirksPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player player = event.getPlayer();
        PlayerInventory inv = player.getInventory();
        boolean mainHand = ZayceRod.isRod(inv.getItemInMainHand());
        ItemStack rod = mainHand ? inv.getItemInMainHand() : inv.getItemInOffHand();
        if (!ZayceRod.isRod(rod)) return;
        ZayceKrol.Role role = ZayceRod.roleOf(rod);
        if (role == null) return;

        // убираем обычный улов (рыбу/хлам/сокровище) — вместо него будет зайцекрол
        if (event.getCaught() instanceof Item loot) {
            loot.remove();
        }
        event.setExpToDrop(0);

        plugin.zayceTask().spawnOne(player.getLocation(), role);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_RABBIT_AMBIENT, 1f, 1f);
        player.getWorld().spawnParticle(Particle.SPLASH, player.getLocation(), 20, 0.4, 0.2, 0.4, 0.05);

        int left = ZayceRod.decrement(rod);
        if (left <= 0) {
            if (mainHand) {
                inv.setItemInMainHand(null);
            } else {
                inv.setItemInOffHand(null);
            }
        } else if (mainHand) {
            inv.setItemInMainHand(rod);
        } else {
            inv.setItemInOffHand(rod);
        }
        Msg.send(player, "zayce-rod-caught", "%role%", role.display, "%left%", String.valueOf(left));
        if (left <= 0) {
            Msg.send(player, "zayce-rod-empty");
        }
    }
}
