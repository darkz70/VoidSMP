package me.darkz70.quirks.boss;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import me.darkz70.quirks.Keys;
import me.darkz70.quirks.VoidQuirksPlugin;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Уникальные способности (по 3 штуки) для каждого из 9 демонов, плюс спец-ультимативка
 * для финальной пары (Люцифер/Морте) на &lt;=25% ХП. Каждая способность — чистая
 * функция (план, бой) -&gt; эффект: урон/дебаффы/партиклы/звук, вызывается
 * {@link BossManager} по таймеру (чаще в фазе ярости).
 */
final class BossAbilities {

    private BossAbilities() {}

    private static final Map<BossKind, List<BossAbility>> KIT = new EnumMap<>(BossKind.class);
    private static final Map<BossKind, BossAbility> ULTIMATE = new EnumMap<>(BossKind.class);

    /**
     * Стихийные магии (новое, поверх уникальных способностей): у каждого из 8
     * "обычных" демонов — ровно одна стихия, закреплённая по порядку тиров
     * (Ашер→Огонь, Аномия→Тьма, Гулла→Яд, Рагиэль→Молния, Мамон→Земля, Эрис→Воздух,
     * Стагнис→Вода, Люцифер→Лёд) — не случайный выбор при каждом бою, а фиксированная
     * «подпись» демона. Морте — хозяин всех восьми сразу (ещё одно подтверждение,
     * что он, а не Люцифер, истинно сильнейший).
     */
    static {
        KIT.put(BossKind.ASHER, List.of(BossAbilities::charmGaze, BossAbilities::heartbreakNova, BossAbilities::bloodBond,
                BossAbilities::magicFire));
        KIT.put(BossKind.ANOMIA, List.of(BossAbilities::chaosBlink, BossAbilities::lawlessness, BossAbilities::realityWarp,
                BossAbilities::magicShadow));
        KIT.put(BossKind.GULLA, List.of(BossAbilities::devour, BossAbilities::bloat, BossAbilities::belch,
                BossAbilities::magicPoison));
        KIT.put(BossKind.RAGIEL, List.of(BossAbilities::fireLunge, BossAbilities::wrathNova, BossAbilities::flameRoar,
                BossAbilities::magicLightning));
        KIT.put(BossKind.MAMON, List.of(BossAbilities::goldRush, BossAbilities::greedTouch, BossAbilities::midasTouch,
                BossAbilities::magicEarth));
        KIT.put(BossKind.ERIS, List.of(BossAbilities::mirrorBlink, BossAbilities::discordPulse, BossAbilities::chaosBurst,
                BossAbilities::magicAir));
        KIT.put(BossKind.STAGNIS, List.of(BossAbilities::rot, BossAbilities::stasis, BossAbilities::decay,
                BossAbilities::magicWater));
        KIT.put(BossKind.LUCIFER, List.of(BossAbilities::flameCrown, BossAbilities::prideReflect, BossAbilities::fallenLight,
                BossAbilities::magicIce));
        KIT.put(BossKind.MORTE, List.of(BossAbilities::soulReaper, BossAbilities::deathCall,
                BossAbilities::scytheOfFate, BossAbilities::timeStop,
                BossAbilities::magicFire, BossAbilities::magicWater, BossAbilities::magicEarth, BossAbilities::magicAir,
                BossAbilities::magicIce, BossAbilities::magicLightning, BossAbilities::magicPoison, BossAbilities::magicShadow));

        ULTIMATE.put(BossKind.LUCIFER, BossAbilities::prideUltimate);
        ULTIMATE.put(BossKind.MORTE, BossAbilities::reaperUltimate);
    }

    static List<BossAbility> kitOf(BossKind kind) {
        return KIT.getOrDefault(kind, List.of());
    }

    static BossAbility ultimateOf(BossKind kind) {
        return ULTIMATE.get(kind);
    }

    // ---------- общие хелперы ----------

    private static void burst(Location at, Particle particle, int count, double spread, double speed) {
        World world = at.getWorld();
        if (world == null) return;
        world.spawnParticle(particle, at, count, spread, spread, spread, speed);
    }

    private static void ring(Location center, Particle particle, double radius, int points) {
        World world = center.getWorld();
        if (world == null) return;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            Location p = center.clone().add(Math.cos(angle) * radius, 0.3, Math.sin(angle) * radius);
            world.spawnParticle(particle, p, 1, 0, 0, 0, 0);
        }
    }

    private static void knockAway(LivingEntity from, Player target, double power) {
        Vector dir = target.getLocation().toVector().subtract(from.getLocation().toVector());
        if (dir.lengthSquared() < 0.01) dir = new Vector(1, 0, 0);
        dir = dir.normalize().setY(0.3).multiply(power);
        target.setVelocity(target.getVelocity().add(dir));
    }

    /**
     * Гарантированно накладывает Медлительность заданного уровня — по заявке Лёши
     * («замедляющие эффекты чтоб было 100%»). Со времён 1.15.2 Bukkit больше НЕ заменяет
     * существующий эффект того же типа новым более слабым (он просто "откладывается" и
     * ждёт, пока истечёт старый, более сильный/долгий) — то есть, если игрок уже был
     * слегка замедлен чем-то другим, способность босса могла визуально "не сработать".
     * Явный снять-и-наложить-заново гарантирует, что именно ЭТОТ эффект применится сразу.
     */
    private static void forceSlow(LivingEntity target, int ticks, int amplifier) {
        if (target.hasPotionEffect(PotionEffectType.SLOWNESS)) {
            target.removePotionEffect(PotionEffectType.SLOWNESS);
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amplifier, false, true));
    }

    // ================= 1. АШЕР — СТРАСТЬ =================

    /** Чарующий взгляд: Слепота+Тошнота рядом + затягивает игроков к себе. */
    private static void charmGaze(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        burst(at.clone().add(0, 1.2, 0), Particle.HEART, 14, 1.5, 0.02);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_WITCH_CELEBRATE, 1f, 0.6f);
        for (Player p : fight.playersInRadius(8)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 60, 0, false, true));
            Vector pull = fight.entity.getLocation().toVector().subtract(p.getLocation().toVector())
                    .normalize().setY(0.15).multiply(0.5);
            p.setVelocity(p.getVelocity().add(pull));
        }
    }

    /** Разбитое сердце: кольцо партиклов-сердец + урон/слабость рядом. */
    private static void heartbreakNova(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.HEART, 3.5, 20);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.7f);
        for (Player p : fight.playersInRadius(5)) {
            p.damage(3.0, fight.entity);
            p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, false, true));
        }
    }

    /** Любовная связь: высасывает здоровье ближайшего игрока себе. */
    private static void bloodBond(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(10);
        if (target == null) return;
        double steal = Math.max(2.0, target.getHealth() * 0.12);
        target.damage(steal, fight.entity);
        AttributeInstance hp = fight.entity.getAttribute(Attribute.MAX_HEALTH);
        double max = hp != null ? hp.getValue() : fight.kind.maxHealth;
        fight.entity.setHealth(Math.min(max, fight.entity.getHealth() + steal));
        Location from = fight.entity.getLocation().add(0, 1, 0);
        Location to = target.getLocation().add(0, 1, 0);
        double dist = from.distance(to);
        for (double d = 0; d < dist; d += 0.5) {
            Location p = from.clone().add(to.clone().subtract(from).toVector().normalize().multiply(d));
            fight.entity.getWorld().spawnParticle(Particle.HEART, p, 1, 0, 0, 0, 0);
        }
        fight.entity.getWorld().playSound(from, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 0.5f);
    }

    // ================= 2. АНОМИЯ — БЕЗНРАВСТВЕННОСТЬ =================

    private static void chaosBlink(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        burst(at.clone().add(0, 1, 0), Particle.WITCH, 20, 1.2, 0.05);
        for (Player p : fight.playersInRadius(10)) {
            knockAway(fight.entity, p, 0.9 + ThreadLocalRandom.current().nextDouble(0.6));
            p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 60, 0, false, true));
        }
    }

    private static final PotionEffectType[] LAWLESS_POOL = {
            PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.DARKNESS, PotionEffectType.POISON};

    private static void lawlessness(VoidQuirksPlugin plugin, BossFight fight) {
        burst(fight.entity.getLocation().add(0, 1, 0), Particle.SQUID_INK, 16, 1.0, 0.02);
        for (Player p : fight.playersInRadius(10)) {
            PotionEffectType type = LAWLESS_POOL[ThreadLocalRandom.current().nextInt(LAWLESS_POOL.length)];
            p.addPotionEffect(new PotionEffect(type, 100, 0, false, true));
        }
    }

    private static void realityWarp(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.PORTAL, 4, 24);
        for (Player p : fight.playersInRadius(6)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 20, 1, false, true));
        }
    }

    // ================= 3. ГУЛЛА — ЧРЕВОУГОДИЕ =================

    private static void devour(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        burst(at.clone().add(0, 1, 0), Particle.CRIMSON_SPORE, 16, 1.0, 0.02);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_GENERIC_EAT, 1f, 0.6f);
        boolean fed = false;
        for (Player p : fight.playersInRadius(6)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 200, 1, false, true));
            fed = true;
        }
        if (fed) {
            AttributeInstance hp = fight.entity.getAttribute(Attribute.MAX_HEALTH);
            double max = hp != null ? hp.getValue() : fight.kind.maxHealth;
            fight.entity.setHealth(Math.min(max, fight.entity.getHealth() + max * 0.05));
        }
    }

    private static void bloat(VoidQuirksPlugin plugin, BossFight fight) {
        AttributeInstance scale = fight.entity.getAttribute(Attribute.SCALE);
        AttributeInstance dmg = fight.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (scale != null) scale.setBaseValue(Math.min(2.2, scale.getBaseValue() + 0.25));
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() + 2.0);
        burst(fight.entity.getLocation(), Particle.CRIMSON_SPORE, 24, 0.6, 0.08);
        fight.entity.getWorld().playSound(fight.entity.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.6f);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!fight.entity.isValid()) return;
            AttributeInstance s2 = fight.entity.getAttribute(Attribute.SCALE);
            AttributeInstance d2 = fight.entity.getAttribute(Attribute.ATTACK_DAMAGE);
            if (s2 != null) s2.setBaseValue(Math.max(1.0, s2.getBaseValue() - 0.25));
            if (d2 != null) d2.setBaseValue(Math.max(fight.kind.attackDamage, d2.getBaseValue() - 2.0));
        }, 160L);
    }

    private static void belch(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.SQUID_INK, 4, 18);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_FOX_SNIFF, 1f, 0.5f);
        for (Player p : fight.playersInRadius(5)) {
            knockAway(fight.entity, p, 0.7);
            p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0, false, true));
        }
    }

    // ================= 4. РАГИЭЛЬ — ГНЕВ =================

    private static void fireLunge(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(12);
        if (target == null) return;
        double dist = target.getLocation().distance(fight.entity.getLocation());
        if (dist <= 4.0) {
            target.damage(fight.kind.attackDamage * 0.6, fight.entity);
            target.setFireTicks(60);
            ring(fight.entity.getLocation(), Particle.FLAME, 2.5, 14);
        } else {
            Vector dir = target.getLocation().toVector().subtract(fight.entity.getLocation().toVector())
                    .normalize().setY(0.4).multiply(1.4);
            fight.entity.setVelocity(dir);
            burst(fight.entity.getLocation(), Particle.FLAME, 10, 0.4, 0.02);
        }
    }

    private static void wrathNova(VoidQuirksPlugin plugin, BossFight fight) {
        double missing = 1.0 - fight.healthFraction();
        double dmg = 4.0 + missing * 6.0;
        Location at = fight.entity.getLocation();
        ring(at, Particle.FLAME, 5, 26);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_BLAZE_SHOOT, 1f, 0.6f);
        for (Player p : fight.playersInRadius(5)) {
            p.damage(dmg, fight.entity);
            knockAway(fight.entity, p, 0.8);
        }
    }

    private static void flameRoar(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        burst(at.clone().add(0, 1, 0), Particle.FLAME, 30, 1.2, 0.04);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_RAVAGER_ROAR, 1f, 0.8f);
        for (Player p : fight.playersInRadius(6)) {
            p.setFireTicks(Math.max(p.getFireTicks(), 40));
        }
    }

    // ================= 5. МАМОН — АЛЧНОСТЬ =================

    private static void goldRush(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(14);
        if (target == null) return;
        Location from = fight.entity.getLocation().add(0, 1.2, 0);
        Location to = target.getLocation().add(0, 1, 0);
        double dist = from.distance(to);
        Vector dir = to.clone().subtract(from).toVector().normalize();
        for (double d = 0; d < dist; d += 0.6) {
            fight.entity.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, from.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
        target.damage(fight.kind.attackDamage * 0.5, fight.entity);
        fight.entity.getWorld().playSound(from, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.6f);
    }

    private static void greedTouch(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(8);
        if (target == null) return;
        int stolen = Math.min(target.getTotalExperience(), 20);
        if (stolen > 0) target.giveExp(-stolen);
        AttributeInstance dmg = fight.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (dmg != null) {
            double base = dmg.getBaseValue();
            dmg.setBaseValue(base + 1.0);
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (fight.entity.isValid()) dmg.setBaseValue(Math.max(fight.kind.attackDamage, dmg.getBaseValue() - 1.0));
            }, 100L);
        }
        burst(target.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 10, 0.4, 0.02);
    }

    private static void midasTouch(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.HAPPY_VILLAGER, 4.5, 20);
        fight.entity.getWorld().playSound(at, Sound.BLOCK_ANVIL_LAND, 0.7f, 1.6f);
        for (Player p : fight.playersInRadius(6)) {
            p.damage(2.0, fight.entity);
            forceSlow(p, 100, 1);
        }
    }

    // ================= 6. ЭРИС — РАЗДОР =================

    private static void mirrorBlink(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(12);
        if (target == null) return;
        Location old = fight.entity.getLocation();
        burst(old, Particle.PORTAL, 20, 0.5, 0.05);
        Vector back = old.toVector().subtract(target.getLocation().toVector()).normalize().multiply(3);
        Location dest = target.getLocation().add(back).add(0, 0.2, 0);
        dest.setDirection(target.getLocation().subtract(dest).toVector());
        if (dest.getWorld() != null) {
            fight.entity.teleport(dest);
            burst(dest, Particle.PORTAL, 20, 0.5, 0.05);
            fight.entity.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
        }
    }

    private static void discordPulse(VoidQuirksPlugin plugin, BossFight fight) {
        List<Player> players = fight.playersInRadius(8);
        burst(fight.entity.getLocation().add(0, 1, 0), Particle.PORTAL, 16, 1.0, 0.03);
        for (int i = 0; i < players.size(); i++) {
            for (int j = i + 1; j < players.size(); j++) {
                Player a = players.get(i);
                Player b = players.get(j);
                if (a.getLocation().distanceSquared(b.getLocation()) > 16) continue;
                Vector push = a.getLocation().toVector().subtract(b.getLocation().toVector());
                if (push.lengthSquared() < 0.01) continue;
                push = push.normalize().setY(0.1).multiply(0.6);
                a.setVelocity(a.getVelocity().add(push));
                b.setVelocity(b.getVelocity().add(push.multiply(-1)));
            }
            players.get(i).addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 60, 0, false, true));
        }
    }

    private static void chaosBurst(VoidQuirksPlugin plugin, BossFight fight) {
        List<Player> players = fight.playersInRadius(12);
        int n = Math.min(3, players.size());
        for (int i = 0; i < n; i++) {
            Player target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            burst(target.getLocation().add(0, 1, 0), Particle.EXPLOSION, 1, 0, 0);
            burst(target.getLocation().add(0, 1, 0), Particle.PORTAL, 14, 0.6, 0.04);
            target.damage(3.0, fight.entity);
        }
    }

    // ================= 7. СТАГНИС — ДЕГРАДАЦИЯ =================

    private static void rot(VoidQuirksPlugin plugin, BossFight fight) {
        burst(fight.entity.getLocation().add(0, 1, 0), Particle.SQUID_INK, 16, 1.0, 0.01);
        for (Player p : fight.playersInRadius(6)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 100, 1, false, true));
            forceSlow(p, 100, 0);
        }
    }

    private static void stasis(VoidQuirksPlugin plugin, BossFight fight) {
        AttributeInstance hp = fight.entity.getAttribute(Attribute.MAX_HEALTH);
        double max = hp != null ? hp.getValue() : fight.kind.maxHealth;
        fight.entity.setHealth(Math.min(max, fight.entity.getHealth() + max * 0.04));
        if (fight.entity instanceof org.bukkit.entity.Mob mob) {
            mob.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 1, false, false));
        }
        burst(fight.entity.getLocation(), Particle.CRIMSON_SPORE, 14, 0.6, 0.01);
    }

    private static void decay(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.SQUID_INK, 4.5, 22);
        for (Player p : fight.playersInRadius(5)) {
            p.damage(2.0, fight.entity);
        }
        int converted = 0;
        for (int dx = -2; dx <= 2 && converted < 5; dx++) {
            for (int dz = -2; dz <= 2 && converted < 5; dz++) {
                var block = at.getWorld().getBlockAt(at.getBlockX() + dx, at.getBlockY() - 1, at.getBlockZ() + dz);
                if (block.getType() == org.bukkit.Material.GRASS_BLOCK) {
                    block.setType(org.bukkit.Material.DIRT);
                    converted++;
                }
            }
        }
    }

    // ================= 8. ЛЮЦИФЕР — ГОРДЫНЯ =================

    private static void flameCrown(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.FLAME, 5, 30);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_BLAZE_BURN, 1f, 0.5f);
        for (Player p : fight.playersInRadius(5)) {
            p.damage(fight.kind.attackDamage * 0.5, fight.entity);
            p.setFireTicks(60);
        }
    }

    private static void prideReflect(VoidQuirksPlugin plugin, BossFight fight) {
        fight.reflectUntil = System.currentTimeMillis() + 5000;
        burst(fight.entity.getLocation().add(0, 1, 0), Particle.END_ROD, 24, 0.6, 0.05);
        fight.entity.getWorld().playSound(fight.entity.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.4f);
        for (Player p : fight.playersInRadius(40)) {
            p.sendMessage(net.kyori.adventure.text.Component.text(
                    "☠ Люцифер: \"Твои удары обратятся против тебя самого!\"", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        }
    }

    private static void fallenLight(VoidQuirksPlugin plugin, BossFight fight) {
        List<Player> players = fight.playersInRadius(16);
        int n = Math.min(2, players.size());
        for (int i = 0; i < n; i++) {
            Player target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
            Location base = target.getLocation();
            for (double y = 8; y >= 0; y -= 0.6) {
                fight.entity.getWorld().spawnParticle(Particle.FLAME, base.clone().add(0, y, 0), 1, 0, 0, 0, 0);
            }
            target.damage(fight.kind.attackDamage * 0.55, fight.entity);
            target.getWorld().playSound(base, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);
        }
    }

    /** Ультимативка Люцифера на &lt;=25% ХП: разовый мощный нова-взрыв гордыни. */
    private static void prideUltimate(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.FLAME, 7, 40);
        ring(at, Particle.END_ROD, 4, 30);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_WITHER_SPAWN, 1f, 0.7f);
        for (Player p : fight.playersInRadius(40)) {
            p.sendMessage(net.kyori.adventure.text.Component.text(
                    "☠ Люцифер: \"Я — венец творения! Склонитесь!\"", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        }
        for (Player p : fight.playersInRadius(8)) {
            p.damage(7.0, fight.entity);
            knockAway(fight.entity, p, 1.3);
        }
    }

    // ================= 9. МОРТЕ — СМЕРТЬ (сильнейший) =================

    private static void soulReaper(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        burst(at.clone().add(0, 1, 0), Particle.SOUL, 20, 1.0, 0.05);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_WITHER_AMBIENT, 0.8f, 0.6f);
        boolean hit = false;
        for (Player p : fight.playersInRadius(6)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1, false, true));
            hit = true;
        }
        if (hit) {
            AttributeInstance hp = fight.entity.getAttribute(Attribute.MAX_HEALTH);
            double max = hp != null ? hp.getValue() : fight.kind.maxHealth;
            fight.entity.setHealth(Math.min(max, fight.entity.getHealth() + max * 0.06));
        }
    }

    private static void deathCall(VoidQuirksPlugin plugin, BossFight fight) {
        if (fight.minions.size() >= 2) return;
        Location at = fight.entity.getLocation();
        WitherSkeleton minion = at.getWorld().spawn(at.clone().add(ThreadLocalRandom.current().nextInt(-3, 4), 0,
                ThreadLocalRandom.current().nextInt(-3, 4)), WitherSkeleton.class);
        minion.getPersistentDataContainer().set(Keys.noLoot, PersistentDataType.BYTE, (byte) 1);
        minion.getPersistentDataContainer().set(Keys.bossMinionOwner, PersistentDataType.STRING, fight.entity.getUniqueId().toString());
        minion.customName(net.kyori.adventure.text.Component.text("Слуга Морте",
                net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
        minion.setCustomNameVisible(true);
        fight.minions.add(minion.getUniqueId());
        burst(at, Particle.SOUL, 24, 0.8, 0.05);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.2f);
    }

    private static void scytheOfFate(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(4);
        if (target == null) return;
        target.damage(fight.kind.attackDamage * 0.8, fight.entity);
        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, true));
        forceSlow(target, 60, 1);
        burst(target.getLocation().add(0, 1, 0), Particle.SOUL, 16, 0.5, 0.05);
    }

    /**
     * Фирменная способность Морте — «остановка времени» (как у причуды «Демон Азарта»,
     * см. {@link me.darkz70.quirks.mechanic.DemonAzartaSystem}): игроки рядом замирают
     * на несколько секунд (не двигаются, не бьют, не едят/не строят), но УРОН по ним
     * не блокируется — Морте тем временем бьёт свободно. В конце замирания — штрафной
     * удар по ближайшему, кто ещё не отошёл. Подчёркивает лор: он не просто самый
     * сильный демон, у него есть абсолютно уникальный, не повторяющийся трюк.
     */
    private static void timeStop(VoidQuirksPlugin plugin, BossFight fight) {
        List<Player> targets = fight.playersInRadius(14);
        if (targets.isEmpty()) return;
        long durationMillis = 4000;
        Location at = fight.entity.getLocation();
        fight.entity.getWorld().playSound(at, Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.8f);
        ring(at, Particle.SOUL, 5, 30);
        burst(at.clone().add(0, 1, 0), Particle.REVERSE_PORTAL, 30, 1.2, 0.02);

        net.kyori.adventure.title.Title.Times times = net.kyori.adventure.title.Title.Times.times(
                java.time.Duration.ofMillis(200), java.time.Duration.ofMillis(durationMillis), java.time.Duration.ofMillis(300));
        net.kyori.adventure.title.Title title = net.kyori.adventure.title.Title.title(
                net.kyori.adventure.text.Component.text("ВРЕМЯ ОСТАНОВЛЕНО",
                        net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY),
                net.kyori.adventure.text.Component.text("Морте играет со временем, пока ты скован...",
                        net.kyori.adventure.text.format.NamedTextColor.GRAY),
                times);
        for (Player p : targets) {
            plugin.bossManager().freezeTime(fight, p, durationMillis);
            p.showTitle(title);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.4f);
        }

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = (int) (durationMillis / 1000L * 20L);

            @Override
            public void run() {
                ticks -= 5;
                if (!fight.entity.isValid() || fight.entity.isDead()) {
                    cancel();
                    return;
                }
                for (Player p : targets) {
                    if (!p.isOnline() || !fight.isTimeFrozen(p.getUniqueId())) continue;
                    p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 10, 0.3, 0.6, 0.3, 0.01);
                    p.getWorld().spawnParticle(Particle.SOUL, p.getLocation(), 4, 0.25, 0.1, 0.25, 0.01);
                }
                if (ticks <= 0) {
                    for (Player p : targets) {
                        if (p.isOnline()) {
                            p.sendMessage(net.kyori.adventure.text.Component.text("Время снова идёт...",
                                    net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
                        }
                    }
                    Player punish = fight.nearestPlayer(6);
                    if (punish != null) {
                        punish.damage(fight.kind.attackDamage * 0.7, fight.entity);
                        burst(punish.getLocation().add(0, 1, 0), Particle.SOUL, 14, 0.5, 0.04);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 5L, 5L);
    }

    /** Ультимативка Морте на &lt;=25% ХП: он сбрасывает маску — "на деле сильнейший". */
    private static void reaperUltimate(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        ring(at, Particle.SOUL, 8, 40);
        ring(at, Particle.SQUID_INK, 5, 30);
        fight.entity.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.4f);
        for (Player p : fight.playersInRadius(40)) {
            p.sendMessage(net.kyori.adventure.text.Component.text(
                    "☠ Морте: \"Люцифер верил, что он сильнейший... Он ошибался.\"",
                    net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
        }
        for (Player p : fight.playersInRadius(9)) {
            p.damage(9.0, fight.entity);
            p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1, false, true));
            knockAway(fight.entity, p, 1.4);
        }
        AttributeInstance dmg = fight.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() + 4.0);
    }

    // ================= СТИХИЙНЫЕ МАГИИ (Ашер..Люцифер — по одной, Морте — все) =================

    /** Огонь (Ашер): огненный снаряд в ближайшего игрока — урон + поджиг. */
    private static void magicFire(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(14);
        if (target == null) return;
        Location from = fight.entity.getLocation().add(0, 1.3, 0);
        Location to = target.getLocation().add(0, 1, 0);
        Vector dir = to.clone().subtract(from).toVector().normalize();
        double dist = from.distance(to);
        World world = from.getWorld();
        for (double d = 0; d < dist; d += 0.5) {
            world.spawnParticle(Particle.FLAME, from.clone().add(dir.clone().multiply(d)), 1, 0.05, 0.05, 0.05, 0.0);
        }
        world.playSound(from, Sound.ENTITY_BLAZE_SHOOT, 1f, 0.9f);
        target.damage(fight.kind.attackDamage * 0.55, fight.entity);
        target.setFireTicks(Math.max(target.getFireTicks(), 80));
        burst(to, Particle.LAVA, 6, 0.3, 0.02);
    }

    /** Вода (Стагнис): волна воды — толкает и топит/замедляет всех рядом. */
    private static void magicWater(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        World world = at.getWorld();
        ring(at, Particle.SPLASH, 4, 24);
        world.playSound(at, Sound.ENTITY_GENERIC_SPLASH, 1f, 0.8f);
        for (Player p : fight.playersInRadius(7)) {
            knockAway(fight.entity, p, 0.9);
            forceSlow(p, 80, 1);
            p.damage(1.5, fight.entity);
        }
    }

    /** Земля (Мамон): шипы из-под земли — урон + подброс. */
    private static void magicEarth(VoidQuirksPlugin plugin, BossFight fight) {
        World world = fight.entity.getWorld();
        for (Player p : fight.playersInRadius(7)) {
            Location at = p.getLocation();
            world.spawnParticle(Particle.BLOCK, at, 30, 0.4, 0.6, 0.4, 0.0,
                    org.bukkit.Material.STONE.createBlockData());
            world.playSound(at, Sound.BLOCK_STONE_BREAK, 1f, 0.7f);
            p.damage(fight.kind.attackDamage * 0.5, fight.entity);
            Vector up = p.getVelocity().setY(0.55);
            p.setVelocity(up);
        }
    }

    /** Воздух (Эрис): порыв ветра — отбрасывает всех рядом и ненадолго поднимает в воздух. */
    private static void magicAir(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        World world = at.getWorld();
        burst(at.clone().add(0, 1, 0), Particle.CLOUD, 30, 1.4, 0.08);
        world.playSound(at, Sound.ITEM_ELYTRA_FLYING, 1f, 1.2f);
        for (Player p : fight.playersInRadius(8)) {
            knockAway(fight.entity, p, 1.5);
            p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 25, 0, false, true));
        }
    }

    /** Лёд (Люцифер): ледяной выстрел — урон + заморозка (медленность и слабость). */
    private static void magicIce(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(14);
        if (target == null) return;
        Location from = fight.entity.getLocation().add(0, 1.3, 0);
        Location to = target.getLocation().add(0, 1, 0);
        Vector dir = to.clone().subtract(from).toVector().normalize();
        double dist = from.distance(to);
        World world = from.getWorld();
        for (double d = 0; d < dist; d += 0.5) {
            world.spawnParticle(Particle.SNOWFLAKE, from.clone().add(dir.clone().multiply(d)), 1, 0.05, 0.05, 0.05, 0.0);
        }
        world.playSound(from, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        target.damage(fight.kind.attackDamage * 0.5, fight.entity);
        forceSlow(target, 100, 2);
        target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, false, true));
    }

    /** Молния (Рагиэль): удар молнии (только визуальный разряд, без поджога мира) по ближайшему игроку. */
    private static void magicLightning(VoidQuirksPlugin plugin, BossFight fight) {
        Player target = fight.nearestPlayer(16);
        if (target == null) return;
        World world = target.getWorld();
        world.strikeLightningEffect(target.getLocation());
        target.damage(fight.kind.attackDamage * 0.65, fight.entity);
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, true));
        for (Player other : fight.playersInRadius(4)) {
            if (other.equals(target)) continue;
            other.damage(fight.kind.attackDamage * 0.3, fight.entity);
            world.strikeLightningEffect(other.getLocation());
        }
    }

    /** Яд (Гулла): облако токсинов под игроками рядом — урон во времени + тошнота. */
    private static void magicPoison(VoidQuirksPlugin plugin, BossFight fight) {
        World world = fight.entity.getWorld();
        for (Player p : fight.playersInRadius(7)) {
            world.spawnParticle(Particle.DUST, p.getLocation().add(0, 0.2, 0), 25, 0.5, 0.3, 0.5, 0.0,
                    new Particle.DustOptions(org.bukkit.Color.fromRGB(0x4CAF2E), 1.3f));
            p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 1, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 60, 0, false, true));
        }
        world.playSound(fight.entity.getLocation(), Sound.ENTITY_SLIME_SQUISH, 1f, 0.5f);
    }

    /** Тьма (Аномия): волна тени — слепота + уязвимость, едва заметный силуэт демона во тьме. */
    private static void magicShadow(VoidQuirksPlugin plugin, BossFight fight) {
        Location at = fight.entity.getLocation();
        World world = at.getWorld();
        ring(at, Particle.SCULK_SOUL, 5, 28);
        world.playSound(at, Sound.ENTITY_WARDEN_ROAR, 0.5f, 1.5f);
        for (Player p : fight.playersInRadius(9)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 0, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, false, true));
            p.damage(2.0, fight.entity);
        }
    }
}
