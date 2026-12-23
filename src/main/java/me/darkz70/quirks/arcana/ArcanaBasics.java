package me.darkz70.quirks.arcana;

import me.darkz70.quirks.VoidQuirksPlugin;
import me.darkz70.quirks.magic.MagicSystem;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

/**
 * Базовые заклинания L1-L3 (удар/щит/рывок) всех 12 стихий Arcana — общий костяк из
 * {@link ArcanaEffects#bolt}/{@link ArcanaEffects#shield}/{@link ArcanaEffects#dash}
 * плюс уникальный ВТОРИЧНЫЙ эффект по стихии, навешанный поверх. L4-5 (способности) и
 * ульти остаются в {@link ArcanaEffects#buff}/{@link ArcanaUltimates} — здесь только
 * L1-3, вызывается напрямую из {@link ArcanaSpells}.
 */
final class ArcanaBasics {

    private ArcanaBasics() {}

    // ---------- L1: «удар» ----------

    static void castL1(VoidQuirksPlugin plugin, Player caster, Arcana element, int level,
            double damage, double range) {
        LivingEntity target = ArcanaEffects.bolt(caster, element, damage, range);
        if (target == null) return;
        switch (element) {
            case WATER -> {
                target.setFireTicks(0);
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, false, true));
            }
            case EARTH -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, true));
                target.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60, 1, false, true));
            }
            case FIRE -> target.setFireTicks(80);
            case WIND -> {
                Vector knock = target.getLocation().toVector().subtract(caster.getLocation().toVector())
                        .normalize().setY(0.4).multiply(1.4);
                target.setVelocity(target.getVelocity().add(knock));
            }
            case ICE -> {
                // «Раскол»: если цель уже была переохлаждена (замедлена) до этого удара —
                // наносим бонусный урон и снимаем замедление («раскалываем» лёд на ней).
                // Иначе — обычная заморозка. Комбо-механика, завязанная на другие
                // заклинания льда (щит/рывок/прикосновение), а не просто ещё одна слабость.
                if (target.hasPotionEffect(PotionEffectType.SLOWNESS)) {
                    target.damage(damage * 0.6, caster);
                    target.removePotionEffect(PotionEffectType.SLOWNESS);
                    target.getWorld().spawnParticle(org.bukkit.Particle.ITEM_SNOWBALL,
                            target.getLocation().add(0, 1, 0), 20, 0.4, 0.4, 0.4, 0.05);
                    target.getWorld().playSound(target.getLocation(), org.bukkit.Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
                } else {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 3, false, true));
                    ArcanaEffects.frostFlourish(target.getLocation(), 0.6, 12);
                }
            }
            case STONE -> target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 1, false, true));
            case BLOOD -> {
                double heal = Math.min(caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue(),
                        caster.getHealth() + damage * 0.3);
                caster.setHealth(heal);
            }
            case SOUL -> target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, true));
            case PLANTS -> target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0, false, true));
            case ANIMALS -> {
                LivingEntity delayed = target;
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (delayed.isValid() && !delayed.isDead()) {
                            delayed.damage(damage * 0.4, caster);
                            delayed.getWorld().spawnParticle(org.bukkit.Particle.CRIT,
                                    delayed.getLocation().add(0, 1, 0), 10, 0.3, 0.3, 0.3, 0.05);
                        }
                    }
                }.runTaskLater(plugin, 4L);
            }
            case LIGHT -> {
                if (MagicSystem.isUndead(target)) {
                    target.damage(damage * 0.5, caster);
                } else {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, false, true));
                }
            }
            case DARK -> target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0, false, true));
        }
    }

    // ---------- L2: «щит» ----------

    static void castL2(VoidQuirksPlugin plugin, Player caster, Arcana element, int seconds, int absorptionAmplifier) {
        ArcanaEffects.shield(caster, element, seconds, absorptionAmplifier);
        switch (element) {
            case WATER -> {
                caster.setFireTicks(0);
                caster.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, seconds * 20, 0, false, true));
            }
            case EARTH -> caster.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, seconds * 20, 0, false, true));
            case FIRE -> caster.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, seconds * 20, 0, false, true));
            case WIND -> caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, seconds * 20, 1, false, true));
            case ICE -> {
                // Не «ещё один замедляющий дебафф по округе» (это уже L3/L1), а защитная
                // механика: кольцо ледяных шипов вокруг кастера, которое бьёт и
                // замедляет тех, кто подойдёт вплотную — классический «thorns»-щит.
                ArcanaBlockFx.spikes(plugin, caster, Arcana.ICE, 3);
                ArcanaEffects.frostFlourishArea(caster, 3);
            }
            case STONE -> caster.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                    seconds * 20, Math.min(2, absorptionAmplifier), false, true));
            case BLOOD -> caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, seconds * 20, 0, false, true));
            case SOUL -> caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 60, 0, false, true));
            case PLANTS -> caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, seconds * 20, 0, false, true));
            case ANIMALS -> caster.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, seconds * 20, 1, false, true));
            case LIGHT -> debuffNearbyUndead(caster, 8,
                    new PotionEffect(PotionEffectType.WEAKNESS, seconds * 20, 1, false, true));
            case DARK -> debuffNearbyEnemies(caster, 6,
                    new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, false, true));
        }
    }

    // ---------- L3: «рывок» ----------

    static void castL3(VoidQuirksPlugin plugin, Player caster, Arcana element, double power) {
        if (element == Arcana.BLOOD) {
            // кровавый рывок особенный: не перемещение прочь, а лунж на ближайшего врага
            LivingEntity enemy = nearestEnemy(caster, 10);
            if (enemy != null) {
                Vector dir = enemy.getLocation().toVector().subtract(caster.getLocation().toVector())
                        .normalize();
                caster.setVelocity(dir.multiply(power).setY(0.4));
                enemy.damage(3, caster);
                ArcanaEffects.ring(caster, element, 0.8);
                caster.getWorld().playSound(caster.getLocation(), element.sound2(), 1f, 1.3f);
            } else {
                ArcanaEffects.dash(caster, element, power);
            }
            return;
        }
        ArcanaEffects.dash(caster, element, power);
        switch (element) {
            case WATER -> caster.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 100, 0, false, true));
            case EARTH -> bulldoze(caster, 2, 3);
            case FIRE -> igniteNearby(caster, 2, 60);
            case WIND -> caster.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, false, true));
            case ICE -> {
                // «Выброс» на старте рывка: нокбэк-волна без замедления (чисто
                // мобильность/разрыв дистанции) + короткая неуязвимость от урона —
                // отличается и от удара (одиночный раскол), и от щита (шипы на месте).
                ArcanaEffects.nova(caster, element, 3, 0);
                caster.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20, 1, false, true));
                ArcanaEffects.frostFlourish(caster.getLocation(), 2, 16);
            }
            case STONE -> caster.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 0, false, true));
            case SOUL -> caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, false, true));
            case PLANTS -> caster.setHealth(Math.min(
                    caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue(), caster.getHealth() + 2));
            case ANIMALS -> caster.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 100, 1, false, true));
            case LIGHT -> debuffNearbyEnemies(caster, 5,
                    new PotionEffect(PotionEffectType.GLOWING, 100, 0, false, true));
            case DARK -> caster.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, false, true));
            default -> { }
        }
    }

    // ---------- вспомогательные ----------

    @Nullable
    private static LivingEntity nearestEnemy(Player caster, double radius) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || target == caster) continue;
            if (target instanceof Player p && p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            double dist = target.getLocation().distanceSquared(caster.getLocation());
            if (dist < bestDist) {
                bestDist = dist;
                best = target;
            }
        }
        return best;
    }

    private static void debuffNearbyEnemies(Player caster, double radius, PotionEffect effect) {
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || target == caster) continue;
            if (target instanceof Player p && p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            target.addPotionEffect(effect);
        }
    }

    private static void debuffNearbyUndead(Player caster, double radius, PotionEffect effect) {
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || target == caster) continue;
            if (!MagicSystem.isUndead(target)) continue;
            target.addPotionEffect(effect);
        }
    }

    private static void bulldoze(Player caster, double radius, double damage) {
        Location at = caster.getLocation();
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || target == caster) continue;
            if (target instanceof Player p && p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            target.damage(damage, caster);
            Vector knock = target.getLocation().toVector().subtract(at.toVector())
                    .normalize().setY(0.3).multiply(0.8);
            target.setVelocity(target.getVelocity().add(knock));
        }
    }

    private static void igniteNearby(Player caster, double radius, int fireTicks) {
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || target == caster) continue;
            if (target instanceof Player p && p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            target.setFireTicks(fireTicks);
        }
    }
}
