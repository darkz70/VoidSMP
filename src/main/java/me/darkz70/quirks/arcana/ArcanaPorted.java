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
        boolean chilled = false;
        LivingEntity target = ArcanaEffects.bolt(caster, element, damage, 22);
        if (target != null) {
            // Для льда запоминаем «был ли уже переохлаждён» ДО того, как навесим
            // замедление ниже — это завязывает «Ледяной взрыв» на ту же комбо-логику
            // «раскола», что и у L1-удара, но в масштабе площади.
            if (element == Arcana.ICE) chilled = target.hasPotionEffect(PotionEffectType.SLOWNESS);
            Location at = target.getLocation();
            for (Entity e : target.getNearbyEntities(2.5, 2.5, 2.5)) {
                if (e instanceof LivingEntity victim && e != caster) {
                    victim.damage(damage * 0.5, caster);
                    if (element == Arcana.ICE) {
                        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, true));
                    }
                }
            }
            at.getWorld().spawnParticle(element.particle(), at, 30, 1.2, 1.0, 1.2, 0.03);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 1.1f);
            if (element == Arcana.ICE) {
                if (chilled) {
                    // «Раскол»: добивающий бонус-урон по уже охлаждённой цели.
                    target.damage(damage * 0.5, caster);
                } else {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2, false, true));
                }
            }
        }
        ArcanaGeo.starBurst(caster, element, 1.8, 8);
    }

    /** Огонь: «Аура стихии» — поглощение урона на время (аналог старой ауры). */
    static void elementalAura(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        int seconds = 20 + level / 2;
        ArcanaEffects.buff(caster, element, PotionEffectType.ABSORPTION, seconds, Math.min(1, level / 20));
        ArcanaGeo.orbitSphere(caster, element, 1.3);
        if (element == Arcana.ICE) {
            // «Морозная аура»: в отличие от простого поглощения урона, лёд ещё и
            // периодически холодит всех, кто подойдёт вплотную — зона отторжения,
            // а не просто щит.
            int ticks = seconds * 20;
            new BukkitRunnable() {
                int elapsed = 0;
                @Override
                public void run() {
                    if (!caster.isOnline() || elapsed >= ticks) { cancel(); return; }
                    for (Entity e : caster.getNearbyEntities(4, 4, 4)) {
                        if (e instanceof LivingEntity t && e != caster) {
                            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, true));
                        }
                    }
                    ArcanaEffects.frostFlourish(caster.getLocation(), 2, 10);
                    elapsed += 40;
                }
            }.runTaskTimer(plugin, 0L, 40L);
        }
    }

    /** Огонь: «Резист стихии» — длинное сопротивление + собственный бафф стихии. */
    static void elementalResist(Player caster, Arcana element, int level) {
        int seconds = 180 + level * 4;
        ArcanaEffects.buff(caster, element, PotionEffectType.RESISTANCE, seconds, Math.min(1, level / 25));
        ArcanaEffects.buff(caster, element, element.buffA(), seconds, 0);
        if (element == Arcana.ICE) {
            // Лёд не горит — добавляем Огнестойкость поверх обычной устойчивости,
            // а не дублируем Resistance (buffA у льда и так Resistance).
            ArcanaEffects.buff(caster, element, PotionEffectType.FIRE_RESISTANCE, seconds, 0);
        }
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
                if (element == Arcana.ICE) {
                    // «Ледяные стражи» дополнительно сковывают пойманных на каждом
                    // пульсе — урон+CC вместе, а не просто периодический урон.
                    for (Entity e : caster.getNearbyEntities(4, 4, 4)) {
                        if (e instanceof LivingEntity t && e != caster) {
                            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1, false, true));
                        }
                    }
                }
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
        if (element == Arcana.ICE) {
            // Лёд дополнительно замедляет всех отброшенных — догнать убегающего
            // станет сложнее, обычный вал просто отталкивает без последствий.
            for (Entity e : caster.getNearbyEntities(5, 5, 5)) {
                if (e instanceof LivingEntity t && e != caster) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, true));
                }
            }
        }
    }

    /** Вода/Земля: «Двойные шипы» — два кольца шипов с задержкой. */
    static void twinSpikes(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        ArcanaBlockFx.spikes(plugin, caster, element, 4);
        Bukkit.getScheduler().runTaskLater(plugin, () -> ArcanaBlockFx.spikes(plugin, caster, element, 6), 8L);
        ArcanaGeo.ringPulseGrow(caster, element, 2, 6);
        // Для льда шипы и так из PACKED_ICE (см. ArcanaBlockFx#spikes) — отдельно
        // ничего не добавляем, визуал/материал уже отличают заклинание от остальных.
    }

    /** Вода/Свет: «Целитель стихии» — себе + союзникам рядом. */
    static void aoeHeal(Player caster, Arcana element, int level) {
        double heal = 4 + level * 0.3;
        var attr = caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        if (attr != null) caster.setHealth(Math.min(attr.getValue(), caster.getHealth() + heal));
        caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, false, true));
        ArcanaBlockFx.healAura(caster, 6);
        ArcanaGeo.orbitSphere(caster, element, 1.0);
        if (element == Arcana.ICE) {
            // «Ледяной родник» вдобавок укрывает лечащихся коркой льда (поглощение) —
            // не просто хил, а хил+защита, в отличие от обычного «родника».
            caster.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 0, false, true));
        }
    }

    /** Ветер: «Вихрь стихии» — притягивает, замедляет и бьёт всех рядом. */
    static void vortexRoot(Player caster, Arcana element, int level) {
        double radius = 5;
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity target) || e == caster) continue;
            Vector pull = caster.getLocation().toVector().subtract(target.getLocation().toVector())
                    .normalize().setY(0.15).multiply(0.6);
            target.setVelocity(target.getVelocity().add(pull));
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    element == Arcana.ICE ? 100 : 60, element == Arcana.ICE ? 4 : 2, false, true));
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
        if (element == Arcana.ICE) {
            // «Ледяное скольжение»: после прыжка — короткий разгон (buffB),
            // отличающий прыжок льда от воздушного прыжка ветра (тот просто парит).
            caster.addPotionEffect(new PotionEffect(element.buffB(), 80, 1, false, true));
        }
    }

    /** Земля: «Кулак стихии» — временная сила для ближнего боя. */
    static void earthFist(Player caster, Arcana element, int level) {
        int seconds = 15 + level / 2;
        if (element == Arcana.ICE) {
            // «Кристальный кулак»: вместо грубой силы — скорость/ловкость (Haste),
            // иначе на льду это был бы третий по счёту «баф силы».
            caster.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, seconds * 20, Math.min(1, level / 20), false, true));
        } else {
            caster.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, seconds * 20, Math.min(1, level / 20), false, true));
        }
        ArcanaGeo.crossBurst(caster, element, 2.5);
    }

    /** Земля: «Стена стихии» — временная баррикада вокруг кастера. */
    static void buildWall(VoidQuirksPlugin plugin, Player caster, Arcana element, int level) {
        ArcanaBlockFx.wall(plugin, caster, element, 3 + Math.min(3, level / 15));
        ArcanaGeo.ringPulseGrow(caster, element, 3, 4);
        // Для льда стена уже строится из PACKED_ICE (см. ArcanaBlockFx#wall) —
        // отдельный материал сам по себе делает заклинание визуально уникальным.
    }

    /** Свет: «Щит-пул стихии» — усиленный временный щит. */
    static void shieldPool(Player caster, Arcana element, int level) {
        int seconds = 20 + level / 2;
        int amp = Math.min(2, 1 + level / 20);
        ArcanaEffects.shield(caster, element, seconds, amp);
        ArcanaGeo.orbitSphere(caster, element, 1.6);
        if (element == Arcana.ICE) {
            // «Ледяной заслон» также отпугивает тех, кто подошёл в момент каста —
            // разовый щелчок CC, а не повтор L2-щита (тот — долгоживущие шипы).
            for (Entity e : caster.getNearbyEntities(3, 3, 3)) {
                if (e instanceof LivingEntity t && e != caster) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, false, true));
                }
            }
        }
    }

    /** Свет: «Кара стихии» — урон по всем враждебным рядом + лечение союзников. */
    static void smiteBurst(Player caster, Arcana element, int level) {
        double radius = 6;
        double damage = 5 + level * 0.3;
        ArcanaBlockFx.radiantPulse(caster, radius, true);
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (e instanceof LivingEntity target && e != caster && !(target instanceof Player)) {
                // Лёд — AoE-версия «раскола» из L1/«Ледяного взрыва»: уже охлаждённые
                // цели получают двойной урон вместо простого попадания.
                boolean chilled = element == Arcana.ICE && target.hasPotionEffect(PotionEffectType.SLOWNESS);
                target.damage(chilled ? damage * 2 : damage, caster);
            }
        }
        ArcanaGeo.starBurst(caster, element, 2.2, 10);
    }

    // ---------- новые «геометрические» заклинания (без привязки к старой стихии) ----------

    /** Спираль частиц + лёгкий урон по площади. */
    static void spiralBurst(Player caster, Arcana element, int level) {
        ArcanaGeo.spiralUp(caster, element, 1.6, 3.0, 3);
        ArcanaEffects.nova(caster, element, 3, 3 + level * 0.2);
        if (element == Arcana.ICE) {
            // Задетые становятся неуклюжими (Mining Fatigue) — иначе это была бы
            // уже третья «просто Slowness» механика подряд.
            for (Entity e : caster.getNearbyEntities(3, 3, 3)) {
                if (e instanceof LivingEntity t && e != caster) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60, 1, false, true));
                }
            }
        }
    }

    /** Звезда из частиц + урон по площади. */
    static void starNova(Player caster, Arcana element, int level) {
        ArcanaGeo.starBurst(caster, element, 2.5, 7);
        ArcanaEffects.nova(caster, element, 3.5, 4 + level * 0.2);
        if (element == Arcana.ICE) {
            // «Снежная слепота»: кратковременная Слепота вместо ещё одного Slowness.
            for (Entity e : caster.getNearbyEntities(3.5, 3.5, 3.5)) {
                if (e instanceof LivingEntity t && e != caster) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, true));
                }
            }
        }
    }

    /** Растущие кольца частиц + замедление пойманных. */
    static void ringPulse(Player caster, Arcana element, int level) {
        ArcanaGeo.ringPulseGrow(caster, element, 4, 5.5);
        for (Entity e : caster.getNearbyEntities(5.5, 2, 5.5)) {
            if (e instanceof LivingEntity target && e != caster) {
                // У льда «пульс» — самый сильный из всех стихий (выше амплитуда и
                // добавочная Mining Fatigue), чтобы не быть неотличимым от остальных 11.
                if (element == Arcana.ICE) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 3, false, true));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 80, 1, false, true));
                } else {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, true));
                }
            }
        }
    }

    /** Орбитальная сфера частиц + кратковременное сопротивление урону. */
    static void orbitShield(Player caster, Arcana element, int level) {
        int seconds = 15 + level / 2;
        ArcanaEffects.buff(caster, element, PotionEffectType.RESISTANCE, seconds, 0);
        ArcanaGeo.orbitSphere(caster, element, 1.8);
        if (element == Arcana.ICE) {
            // Добавляем скольжение (buffB) — мини-версия ультимейта-комбо
            // «сопротивление + скорость», а не голый щит.
            ArcanaEffects.buff(caster, element, element.buffB(), seconds, 0);
        }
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
            if (e instanceof LivingEntity target && e != caster) {
                target.damage(damage, caster);
                if (element == Arcana.ICE) {
                    // Метеор льда примораживает выживших к месту падения.
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 70, 2, false, true));
                }
            }
        }
        point.getWorld().spawnParticle(Particle.EXPLOSION, point, 1);
        point.getWorld().playSound(point, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1f);
    }

    /** Крестовидный удар по земле: отброс + урон по кругу. */
    static void groundSlam(Player caster, Arcana element, int level) {
        ArcanaGeo.crossBurst(caster, element, 4);
        ArcanaBlockFx.pushBack(caster, 4, 1.3);
        ArcanaEffects.nova(caster, element, 4, 5 + level * 0.25);
        if (element == Arcana.ICE) {
            // «Снежный обвал»: отброшенные вдобавок вязнут в сугробе (Slowness).
            for (Entity e : caster.getNearbyEntities(4, 4, 4)) {
                if (e instanceof LivingEntity t && e != caster) {
                    t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1, false, true));
                }
            }
        }
    }

    /** Цепной удар: бьёт цель, затем перескакивает на ближайших соседей. */
    static void chainBolt(Player caster, Arcana element, int level) {
        double damage = 5 + level * 0.25;
        LivingEntity first = ArcanaEffects.bolt(caster, element, damage, 20);
        if (first == null) return;
        LivingEntity last = first;
        int stack = 0;
        for (int i = 0; i < 2; i++) {
            LivingEntity next = nearestOther(last, caster, 4);
            if (next == null) break;
            next.damage(damage * 0.7, caster);
            if (element == Arcana.ICE) {
                // «Цепь мороза»: каждый следующий прыжок холодит сильнее —
                // нарастающий эффект, а не просто повтор одного и того же удара.
                stack++;
                next.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, stack, false, true));
            }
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
