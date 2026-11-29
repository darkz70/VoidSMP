package me.darkz70.quirks.arcana;

import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Заклинания, «портированные» из СТАРОЙ 6-стихийной системы (Огонь/Вода/Ветер/
 * Земля/Свет — Тьма не бралась за основу, см. задачу Лёши) + новые заклинания
 * с геометрическими партикл-узорами ({@link ArcanaGeo}). Каждый метод здесь —
 * обобщённая механика, применимая к ЛЮБОЙ из 12 стихий Арканы (урон/партиклы/
 * звук берутся из переданного {@link Arcana}), раскладка по уровням/стихиям —
 * в {@link ArcanaSpells}.
 */
final class ArcanaPorted {

    private ArcanaPorted() {}

    // ---------- порт из старой системы (пер 5 стихий, без Тьмы) ----------

    /** Огонь: «Большой бум» — тяжёлый снаряд + мини-взрыв по цели. */
    static void bigBoom(Player caster, Arcana element, int level) {
        double damage = 9 + level * 0.6;
        LivingEntity target = ArcanaEffects.bolt(caster, element, damage, 22);
        if (target != null) {
            Location at = target.getLocation();
            for (Entity e : target.getNearbyEntities(2.5, 2.5, 2.5)) {
                if (e instanceof LivingEntity victim && e != caster) {
                    victim.damage(damage * 0.5, caster);
                }
            }
            at.getWorld().spawnParticle(element.particle(), at, 30, 1.2, 1.0, 1.2, 0.03);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 1.1f);
        }
        ArcanaGeo.starBurst(caster, element, 1.8, 8);
    }

    /** Огонь: «Аура стихии» — поглощение урона на время (аналог старой ауры). */
    static void elementalAura(Player caster, Arcana element, int level) {
        int seconds = 20 + level / 2;
        ArcanaEffects.buff(caster, element, PotionEffectType.ABSORPTION, seconds, Math.min(1, level / 20));
        ArcanaGeo.orbitSphere(caster, element, 1.3);
    }

    /** Огонь: «Резист стихии» — длинное сопротивление + собственный бафф стихии. */
    static void elementalResist(Player caster, Arcana element, int level) {
        int seconds = 180 + level * 4;
        ArcanaEffects.buff(caster, element, PotionEffectType.RESISTANCE, seconds, Math.min(1, level / 25));
        ArcanaEffects.buff(caster, element, element.buffA(), seconds, 0);
    }

    /** Огонь: «Мастерство стихии» — оба баффа стихии разом на короткое время. */
    static void dualMastery(Player caster, Arcana element, int level) {
        int seconds = 25 + level / 2;
        int amp = Math.min(2, level / 15);
        ArcanaEffects.buff(caster, element, element.buffA(), seconds, amp);
        ArcanaEffects.buff(caster, element, element.buffB(), seconds, amp);
        ArcanaGeo.ringPulseGrow(caster, element, 3, 2.5);
    }

    /** Огонь: «Стражи стихии» — зеркало призыва блейзов: пульсирующий урон по площади N раз. */
    static void elementalGuardians(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        double damage = 2 + level * 0.1;
        ArcanaGeo.spiralUp(caster, element, 1.5, 2.5, 2);
        new BukkitRunnable() {
            int done = 0;
            @Override
            public void run() {
                if (!caster.isOnline() || done >= 6) {
                    cancel();
                    return;
                }
                ArcanaEffects.nova(caster, element, 4, damage);
                done++;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    /** Вода: «Волна стихии» — отброс + урон по кругу. */
    static void knockbackWave(Player caster, Arcana element, int level) {
        double damage = 4 + level * 0.25;
        ArcanaBlockFx.pushBack(caster, 5, 1.6);
        ArcanaEffects.nova(caster, element, 5, damage);
        ArcanaGeo.ringPulseGrow(caster, element, 4, 5);
    }

    /** Вода/Земля: «Двойные шипы» — два кольца шипов с задержкой. */
    static void twinSpikes(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        ArcanaBlockFx.spikes(plugin, caster, element, 4);
        Bukkit.getScheduler().runTaskLater(plugin, () -> ArcanaBlockFx.spikes(plugin, caster, element, 6), 8L);
        ArcanaGeo.ringPulseGrow(caster, element, 2, 6);
    }

    /** Вода/Свет: «Целитель стихии» — себе + союзникам рядом. */
    static void aoeHeal(Player caster, Arcana element, int level) {
        double heal = 4 + level * 0.3;
        var attr = caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        if (attr != null) caster.setHealth(Math.min(attr.getValue(), caster.getHealth() + heal));
        caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, false, true));
        ArcanaBlockFx.healAura(caster, 6);
        ArcanaGeo.orbitSphere(caster, element, 1.0);
    }

    /** Ветер: «Вихрь стихии» — притягивает, замедляет и бьёт всех рядом. */
    static void vortexRoot(Player caster, Arcana element, int level) {
        double radius = 5;
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || e == caster) continue;
            Vector pull = caster.getLocation().toVector().subtract(target.getLocation().toVector())
                    .normalize().setY(0.15).multiply(0.6);
            target.setVelocity(target.getVelocity().add(pull));
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2, false, true));
            target.damage(3 + level * 0.15, caster);
        }
        ArcanaGeo.spiralUp(caster, element, 2.2, 1.5, 3);
    }

    /** Ветер: «Прыжок бури» — мощный рывок-прыжок без урона от падения. */
    static void stormLeap(Player caster, Arcana element, int level) {
        Vector dir = caster.getLocation().getDirection().setY(0).normalize().multiply(1.6 + level * 0.02);
        caster.setVelocity(dir.setY(1.3));
        caster.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, false, true));
        ArcanaGeo.ringPulseGrow(caster, element, 2, 2);
    }

    /** Земля: «Кулак стихии» — временная сила для ближнего боя. */
    static void earthFist(Player caster, Arcana element, int level) {
        int seconds = 15 + level / 2;
        caster.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, seconds * 20, Math.min(1, level / 20), false, true));
        ArcanaGeo.crossBurst(caster, element, 2.5);
    }

    /** Земля: «Стена стихии» — временная баррикада вокруг кастера. */
    static void buildWall(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        ArcanaBlockFx.wall(plugin, caster, element, 3 + Math.min(3, level / 15));
        ArcanaGeo.ringPulseGrow(caster, element, 3, 4);
    }

    /** Свет: «Щит-пул стихии» — усиленный временный щит. */
    static void shieldPool(Player caster, Arcana element, int level) {
        int seconds = 20 + level / 2;
        int amp = Math.min(2, 1 + level / 20);
        ArcanaEffects.shield(caster, element, seconds, amp);
        ArcanaGeo.orbitSphere(caster, element, 1.6);
    }

    /** Свет: «Кара стихии» — урон по всем враждебным рядом + лечение союзников. */
    static void smiteBurst(Player caster, Arcana element, int level) {
        double radius = 6;
        double damage = 5 + level * 0.3;
        ArcanaBlockFx.radiantPulse(caster, radius, true);
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (e instanceof LivingEntity target && e != caster && !(target instanceof Player)) {
                target.damage(damage, caster);
            }
        }
        ArcanaGeo.starBurst(caster, element, 2.2, 10);
    }

    // ---------- новые «геометрические» заклинания (без привязки к старой стихии) ----------

    /** Спираль частиц + лёгкий урон по площади. */
    static void spiralBurst(Player caster, Arcana element, int level) {
        ArcanaGeo.spiralUp(caster, element, 1.6, 3.0, 3);
        ArcanaEffects.nova(caster, element, 3, 3 + level * 0.2);
    }

    /** Звезда из частиц + урон по площади. */
    static void starNova(Player caster, Arcana element, int level) {
        ArcanaGeo.starBurst(caster, element, 2.5, 7);
        ArcanaEffects.nova(caster, element, 3.5, 4 + level * 0.2);
    }

    /** Растущие кольца частиц + замедление пойманных. */
    static void ringPulse(Player caster, Arcana element, int level) {
        ArcanaGeo.ringPulseGrow(caster, element, 4, 5.5);
        for (Entity e : caster.getNearbyEntities(5.5, 2, 5.5)) {
            if (e instanceof LivingEntity target && e != caster) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, true));
            }
        }
    }

    /** Орбитальная сфера частиц + кратковременное сопротивление урону. */
    static void orbitShield(Player caster, Arcana element, int level) {
        int seconds = 15 + level / 2;
        ArcanaEffects.buff(caster, element, PotionEffectType.RESISTANCE, seconds, 0);
        ArcanaGeo.orbitSphere(caster, element, 1.8);
    }

    /** Метеор — колонна частиц с неба в точку прицела + взрыв. */
    static void meteorDrop(Player caster, Arcana element, int level) {
        Location eye = caster.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = caster.getWorld().rayTraceBlocks(eye, dir, 25, FluidCollisionMode.NEVER, true);
        Location point = hit != null && hit.getHitPosition() != null
                ? hit.getHitPosition().toLocation(caster.getWorld())
                : eye.clone().add(dir.clone().multiply(10));
        ArcanaGeo.columnDown(caster, element, point.clone().add(0, 8, 0), 8);
        double damage = 6 + level * 0.3;
        for (Entity e : point.getWorld().getNearbyEntities(point, 2.5, 2.5, 2.5)) {
            if (e instanceof LivingEntity target && e != caster) target.damage(damage, caster);
        }
        point.getWorld().spawnParticle(Particle.EXPLOSION, point, 1);
        point.getWorld().playSound(point, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1f);
    }

    /** Крестовидный удар по земле: отброс + урон по кругу. */
    static void groundSlam(Player caster, Arcana element, int level) {
        ArcanaGeo.crossBurst(caster, element, 4);
        ArcanaBlockFx.pushBack(caster, 4, 1.3);
        ArcanaEffects.nova(caster, element, 4, 5 + level * 0.25);
    }

    /** Цепной удар: бьёт цель, затем перескакивает на ближайших соседей. */
    static void chainBolt(Player caster, Arcana element, int level) {
        double damage = 5 + level * 0.25;
        LivingEntity first = ArcanaEffects.bolt(caster, element, damage, 20);
        if (first == null) return;
        LivingEntity last = first;
        for (int i = 0; i < 2; i++) {
            LivingEntity next = nearestOther(last, caster, 4);
            if (next == null) break;
            next.damage(damage * 0.7, caster);
            last.getWorld().spawnParticle(element.particle(), last.getLocation().add(0, 1, 0), 10, 0.2, 0.2, 0.2, 0.01);
            last = next;
        }
    }

    private static LivingEntity nearestOther(LivingEntity from, Player caster, double radius) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : from.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || e == caster || e == from) continue;
            double d = target.getLocation().distanceSquared(from.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = target;
            }
        }
        return best;
    }
}
