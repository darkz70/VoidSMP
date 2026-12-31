package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Вся серверная логика «Власти Спектры» (mojmap-имена, Minecraft 26.x):
 * владелец, армия, РТС, тотем, генерал.
 */
public final class SpectraManager {

    private static long tickCounter = 0L;

    private SpectraManager() {}

    // ================= события =================

    public static void registerEvents() {
        ServerPlayNetworking.registerGlobalReceiver(SpectraPayloads.MenuActionPayload.TYPE,
                (payload, context) -> handleAction(context.player(), payload));

        // Невидимое тело-«камера» в РТС не получает урон (кроме линк-смерти от копии).
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer sp) {
                SpectraArmyData army = SpectraStore.get(sp.getUUID());
                if (army != null && army.rtsActive && !army.rtsDeathLink) return false;
            }
            return true;
        });

        // Тотем: если кулдаун истёк и игрок с Властью получает смертельный урон —
        // отменяем смерть, телепортируем на базу, убиваем всех кроме генерала.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damageAmount) -> {
            if (!(entity instanceof ServerPlayer player)) return true;
            if (!hasPower(player)) return true;
            SpectraArmyData army = SpectraStore.get(player.getUUID());
            if (army == null) return true;
            long now = System.currentTimeMillis();
            if (army.totemReadyAt > now) return true; // кулдаун ещё идёт — обычная смерть

            army.totemReadyAt = now + SpectraConfig.CD_TOTEM;

            // убиваем всех солдат, кроме генерала
            List<SpectraArmyData.SoldierData> toRemove = new ArrayList<>();
            for (SpectraArmyData.SoldierData s : army.soldiers) {
                if (s.general) continue;
                toRemove.add(s);
                if (s.entity != null && s.entity.isAlive()) s.entity.discard();
                s.entity = null;
            }
            army.soldiers.removeAll(toRemove);

            // генерал телепортируется к владельцу
            SpectraArmyData.SoldierData gen = army.general();
            if (gen != null && army.generalAlive()) {
                teleportSoldierTo(player, army, gen);
            }

            // владелец — на базу (или в точку спавна мира)
            teleportPlayerToBase(player, army);
            player.setHealth((float) SpectraConfig.OWNER_MAX_HEALTH);
            player.removeAllEffects();
            if (player.level().getServer() != null) SpectraStore.save(player.level().getServer());

            msg(player, "spectra.msg.totem");
            msg(player, "spectra.msg.base_tp");
            return false; // смерть отменена
        });

        // Свои бойцы не бьют владельца и друг друга.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Entity attacker = source.getEntity();
            if (!(attacker instanceof SpectraSoldierEntity soldier)) return true;
            UUID owner = soldier.getOwnerUuid();
            if (owner == null) return true;
            if (entity instanceof ServerPlayer p && p.getUUID().equals(owner)) return false;
            if (entity instanceof SpectraSoldierEntity other && owner.equals(other.getOwnerUuid())) return false;
            return true;
        });
    }

    // ================= тик сервера =================

    private static boolean tickWarned = false;

    public static void tickServer(MinecraftServer server) {
        try {
            tickServerInner(server);
        } catch (Throwable t) {
            if (!tickWarned) {
                tickWarned = true;
                System.err.println("[VoidSpectra] tickServer error (further suppressed): " + t);
                t.printStackTrace();
            }
        }
    }

    private static void tickServerInner(MinecraftServer server) {
        tickCounter++;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean holding = hasPower(player);

            // тело владельца: 4 сердца + дебаффы, пока держит Власть
            applyOwnerBody(player, holding);

            SpectraArmyData army = SpectraStore.get(player.getUUID());
if (!holding) {
                if (army != null) {
                    if (army.rtsActive) exitRts(army);
                    syncOwnerBody(player, army); // уберёт тело РТС и вернёт видимость
                    // Армия слушается, только пока владелец держит Власть: останавливаем всех бойцов.
                    for (SpectraArmyData.SoldierData s : army.soldiers) {
                        if (s.entity != null && s.entity.isAlive()) s.entity.stopMoving();
                    }
                }
                continue;
            }

            army = SpectraStore.getOrCreate(player.getUUID());
            ensureGeneral(player, army);

            // возрождение генерала через 20 минут — рядом с владельцем
            if (!army.generalAlive() && army.generalRespawnAt > 0
                    && System.currentTimeMillis() >= army.generalRespawnAt) {
                army.generalRespawnAt = -1L;
                SpectraArmyData.SoldierData gen = army.general();
                if (gen != null) spawnSoldierNear(player, army, gen);
                msg(player, "spectra.msg.general_back");
                SpectraStore.save(server);
            }

            // сверяем живые сущности каждые 20 тиков
            if (tickCounter % 20L == 0L) reconcile(player, army);

            if (army.rtsReturn != null && !player.isDeadOrDying()) {
                Vec3 rp = army.rtsReturn;
                army.rtsReturn = null;
                player.setDeltaMovement(Vec3.ZERO);
                player.teleportTo(rp.x, rp.y, rp.z); // выход из РТС — обратно в своё тело на якоре
            }
            if (army.rtsActive) {
                tickRtsOwner(player, army);
            }
            syncOwnerBody(player, army);

            // ИИ бойцов
            for (SpectraArmyData.SoldierData s : army.soldiers) {
                SpectraSoldierEntity e = s.entity;
                if (e != null && e.isAlive() && !e.isRemoved()) {
                    tickSoldier(player, army, s, e);
                }
            }
        }

        if (tickCounter % 6000L == 0L) SpectraStore.save(server); // автосейв раз в 5 минут
    }

    private static void applyOwnerBody(ServerPlayer player, boolean holding) {
        double desired = holding ? SpectraConfig.OWNER_MAX_HEALTH : 20.0;
        var attr = player.getAttribute(Attributes.MAX_HEALTH);
        if (attr != null && Math.abs(attr.getBaseValue() - desired) > 0.01) {
            attr.setBaseValue(desired);
        }
        if (holding) {
            if (player.getHealth() > SpectraConfig.OWNER_MAX_HEALTH) {
                player.setHealth((float) SpectraConfig.OWNER_MAX_HEALTH);
            }
            if (tickCounter % 20L == 0L) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, SpectraConfig.OWNER_WEAKNESS, false, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 60, SpectraConfig.OWNER_MINING_FATIGUE, false, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, SpectraConfig.OWNER_SLOWNESS, false, false, true));
            }
        }
    }

    /** Тело в РТС стоит на месте; спам шифта выкидывает владельца из РТС. */
    private static void tickRtsOwner(ServerPlayer player, SpectraArmyData army) {
        if (!army.generalAlive()) {
            exitRts(army);
            msg(player, "spectra.msg.rts_no_general");
            return;
        }
        if (army.rtsAnchor != null) {
            player.setDeltaMovement(Vec3.ZERO);
            // Камера улетает вместе с невидимым телом игрока (как в RON): сервер двигает игрока
            // за паном клиента, чтобы чанки грузились вокруг вида; НПЦ-копия остаётся на якоре.
            double tx = army.rtsAnchor.x + army.rtsPanX;
            double tz = army.rtsAnchor.z + army.rtsPanZ;
            int targetY = player.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    new BlockPos((int) Math.floor(tx), 0, (int) Math.floor(tz))).getY() + 2;
            if (army.rtsCamY == 0) army.rtsCamY = targetY;
            double dy = targetY - army.rtsCamY;
            army.rtsCamY += Math.max(-1.0, Math.min(1.0, dy * 0.2)); // плавный подъём/спуск камеры
            if (player.position().distanceToSqr(new Vec3(tx, army.rtsCamY, tz)) > 0.25) {
                player.teleportTo(tx, army.rtsCamY, tz);
            }
        }

        boolean sneaking = player.isShiftKeyDown();
        long now = System.currentTimeMillis();
        if (sneaking != army.wasSneaking) {
            army.wasSneaking = sneaking;
            if (now - army.shiftWindowStart > SpectraConfig.SHIFT_SPAM_WINDOW_MS) {
                army.shiftWindowStart = now;
                army.shiftToggles = 1;
            } else {
                army.shiftToggles++;
            }
            if (army.shiftToggles >= SpectraConfig.SHIFT_SPAM_THRESHOLD) {
                exitRts(army);
                msg(player, "spectra.msg.rts_shift_eject");
                sendSnapshot(player, army, false);
            }
        }
    }

    /**
     * НПЦ-тело владельца в РТС (как просил Лёша, вид — по аналогии с Reign of Nether):
     * на месте тела стоит копия с тем же ником, скином (клиент) и снаряжением;
     * сам игрок невидим. Смерть тела = смерть игрока (линк, см. onOwnerBodyDeath).
     */
    private static void syncOwnerBody(ServerPlayer player, SpectraArmyData army) {
        boolean want = army.rtsActive && !player.isDeadOrDying();
        SpectraSoldierEntity body = army.ownerBody;
        if (!want) {
            if (body != null) {
                body.discard();
                army.ownerBody = null;
            }
            if (player.isInvisible()) player.setInvisible(false);
            return;
        }
        if (body == null || body.isRemoved() || !body.isAlive()) {
            body = findExistingOwnerBody(player);
        }
        if (body == null || body.isRemoved() || !body.isAlive()) {
            body = spawnOwnerBody(player, army);
        }
        if (body == null) return;
        army.ownerBody = body;
        if (!player.isInvisible()) player.setInvisible(true);
        // тело-«камера» неуязвимо через ALLOW_DAMAGE в registerEvents
        if (tickCounter % 20L == 0L) copyPlayerEquipment(player, body);
    }

    private static SpectraSoldierEntity findExistingOwnerBody(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return null;
        for (Entity ent : level.getAllEntities()) {
            if (ent instanceof SpectraSoldierEntity e && player.getUUID().equals(e.getOwnerBodyUuid())) {
                return e;
            }
        }
        return null;
    }

    private static SpectraSoldierEntity spawnOwnerBody(ServerPlayer player, SpectraArmyData army) {
        if (!(player.level() instanceof ServerLevel level)) return null;
        SpectraSoldierEntity body = new SpectraSoldierEntity(SpectraEntities.SPECTRA_SOLDIER, level);
        body.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        body.bind(army.owner, -2, false);
        body.setOwnerBodyUuid(player.getUUID());
        var pMax = player.getAttribute(Attributes.MAX_HEALTH);
        double hp = pMax != null ? pMax.getBaseValue() : SpectraConfig.OWNER_MAX_HEALTH;
        var bMax = body.getAttribute(Attributes.MAX_HEALTH);
        if (bMax != null) bMax.setBaseValue(hp);
        body.setHealth(player.getHealth());
        body.setCustomName(player.getName());
        body.setCustomNameVisible(true);
        copyPlayerEquipment(player, body);
        level.addFreshEntity(body);
        return body;
    }

    private static void copyPlayerEquipment(ServerPlayer player, SpectraSoldierEntity body) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = player.getItemBySlot(slot);
            body.setItemSlot(slot, s == null ? ItemStack.EMPTY : s.copy());
        }
    }

    /** Линк смерти: смерть НПЦ-тела в РТС убивает самого игрока и выкидывает из РТС. */
    public static void onOwnerBodyDeath(SpectraSoldierEntity body) {
        UUID ownerUuid = body.getOwnerBodyUuid();
        if (ownerUuid == null) return;
        if (!(body.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        if (server == null) return;
        ServerPlayer owner = server.getPlayerList().getPlayer(ownerUuid);
        SpectraArmyData army = SpectraStore.get(ownerUuid);
        if (army != null) {
            army.ownerBody = null;
            if (army.rtsActive) exitRts(army);
        }
        if (owner != null && owner.isAlive()) {
            if (army != null) army.rtsDeathLink = true; // пропускаем ALLOW_DAMAGE для линк-смерти
            owner.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        }
    }

    private static void exitRts(SpectraArmyData army) {
        if (army.rtsAnchor != null) army.rtsReturn = army.rtsAnchor; // тело вернётся на якорь в след. тике
        army.rtsActive = false;
        army.rtsPanX = 0;
        army.rtsPanZ = 0;
        army.rtsCamY = 0;
        army.rtsDeathLink = false;
        army.rtsTargetEntityId = -1;
        army.escortEntityId = -1;
        army.wasSneaking = false;
        army.shiftToggles = 0;
        army.shiftWindowStart = 0L;
        army.rtsAnchor = null;
    }

    // ================= ИИ бойцов =================

    private static void tickSoldier(ServerPlayer owner, SpectraArmyData army,
                                    SpectraArmyData.SoldierData data, SpectraSoldierEntity e) {
        // отключённый полк — боец стоит и ничего не делает (генерал не отключается)
        if (!data.general && data.regimentId >= 0) {
            SpectraArmyData.RegimentData reg = army.regimentById(data.regimentId);
            if (reg != null && !reg.enabled) {
                e.setTerrainAssist(false);
                e.stopMoving();
                return;
            }
        }

        // Микро-контроль (РТС): личный приказ этому бойцу важнее общих режимов армии.
        if (data.microGoal != null || data.microTargetId != null) {
            e.setTerrainAssist(true); // идёт к цели по приказу — можно ломать/строить
            if (data.microTargetId != null) {
                LivingEntity mt = null;
                if (e.level() instanceof ServerLevel lvl) {
                    Entity ent = lvl.getEntity(data.microTargetId);
                    if (ent instanceof LivingEntity le && le.isAlive()) mt = le;
                }
                if (mt == null) {
                    data.microTargetId = null;
                } else {
                    if (e.position().distanceTo(mt.position()) <= 2.9) {
                        e.stopMoving();
                        e.tryAttackWithCooldown(mt);
                    } else {
                        e.setGoal(mt.position());
                    }
                    return;
                }
            }
            if (data.microAttackMove && data.microGoal != null) {
                // attack-move: по пути сканируем врагов в радиусе 12 и бьём их, иначе идём к точке
                LivingEntity scan = nearestEnemyPlayerTo(e, e.position(), 12.0, owner);
                if (scan == null) scan = nearestHostileMob(e);
                if (scan != null && scan.isAlive()) {
                    if (e.position().distanceTo(scan.position()) <= 2.9) {
                        e.stopMoving();
                        e.tryAttackWithCooldown(scan);
                    } else {
                        e.setGoal(scan.position());
                    }
                    return;
                }
            }
            if (data.microGoal != null) {
                if (e.position().distanceTo(data.microGoal) <= 1.2) {
                    data.microGoal = null;
                    data.microAttackMove = false;
                    e.stopMoving();
                } else {
                    e.setGoal(data.microGoal);
                }
                return;
            }
        }

        boolean generalDead = !army.generalAlive();
        Vec3 ownerPos = owner.position();
        LivingEntity target = null;
        Vec3 dest = ownerPos;

        if (army.rtsActive && !generalDead) {
            switch (army.rtsMode) {
                case SpectraConfig.MODE_ESCORT -> {
                    // сопровождение: строй вокруг выбранного кликом своего (ПКМ по нему), иначе вокруг владельца
                    Vec3 anchorPos = ownerPos;
                    Entity esc = escortEntity(e, army);
                    if (esc != null) anchorPos = esc.position();
                    dest = formationPos(anchorPos, army, data, 3.0);
                    target = nearestEnemyPlayerTo(e, anchorPos, 16.0, owner);
                    if (target == null) target = nearestEnemyPlayerTo(e, e.position(), 10.0, owner);
                }
                case SpectraConfig.MODE_RETREAT -> {
                    boolean coiled = System.currentTimeMillis() - army.lastOrderAt > SpectraConfig.RTS_COIL_DELAY_MS;
                    Vec3 centre = coiled ? ownerPos : (army.retreatPoint != null ? army.retreatPoint : ownerPos);
                    double radius = coiled ? 2.0 : 3.0; // «скручивание»: плотное кольцо вокруг владельца
                    dest = formationPos(centre, army, data, radius);
                    double seeRange = coiled ? 5.0 : 12.0;
                    target = nearestEnemyPlayerTo(e, centre, seeRange, owner);
                }
                default -> { // MODE_ATTACK
                    target = rtsTarget(e, army);
                    if (target == null) target = nearestEnemyPlayerTo(e, ownerPos, 24.0, owner);
                    if (target == null && e.level() instanceof ServerLevel sl) {
                        target = nearestHostileMobNear(sl, ownerPos, 24.0);
                    }
                    dest = target != null ? target.position() : formationPos(ownerPos, army, data, 4.0);
                }
            }
        } else if (generalDead) {
            // генерал мёртв: остальные держатся у владельца и атакуют любого, кто подойдёт
            dest = formationPos(ownerPos, army, data, 3.0);
            target = nearestEnemyPlayerTo(e, ownerPos, 12.0, owner);
        } else {
            // обычное время: генерал у владельца, солдаты у генерала
            if (data.general) {
                dest = formationPos(ownerPos, army, data, 2.0);
            } else {
                SpectraArmyData.SoldierData gen = army.general();
                Vec3 anchor = (gen != null && gen.entity != null && gen.entity.isAlive())
                        ? gen.entity.position() : ownerPos;
                dest = formationPos(anchor, army, data, 3.0);
            }
            target = nearestEnemyPlayerTo(e, e.position(), 16.0, owner);
        }

        if (target == null) target = nearestHostileMob(e);
        // Строить/ломать разрешаем только к боевой цели или в РТС-режиме; обычное следование — нет.
        e.setTerrainAssist(army.rtsActive || target != null);

        if (target != null && target.isAlive()) {
            double dist = e.position().distanceTo(target.position());
            if (dist <= 2.9) {
                e.stopMoving();
                e.tryAttackWithCooldown(target);
                return;
            }
            e.setGoal(target.position());
            return;
        }

        dest = dest.add(separationPush(e, army)); // RON: юниты не слипаются в одну точку
        if (e.position().distanceTo(dest) <= 1.2) e.stopMoving();
        else e.setGoal(dest);
    }

    /** RON: локальное расталкивание от своих рядом (ближе 1.5 блока), чтобы строй не слипался. */
    private static Vec3 separationPush(SpectraSoldierEntity self, SpectraArmyData army) {
        double px = 0, pz = 0;
        for (SpectraArmyData.SoldierData s : army.soldiers) {
            SpectraSoldierEntity o = s.entity;
            if (o == null || o == self || !o.isAlive() || o.isRemoved()) continue;
            double dx = self.getX() - o.getX(), dz = self.getZ() - o.getZ();
            double d2 = dx * dx + dz * dz;
            if (d2 > 2.25 || d2 < 1.0e-6) continue;
            double d = Math.sqrt(d2);
            double w = (1.5 - d) / 1.5;
            px += (dx / d) * w;
            pz += (dz / d) * w;
        }
        return new Vec3(px * 0.8, 0, pz * 0.8);
    }

    private static Vec3 formationPos(Vec3 centre, SpectraArmyData army, SpectraArmyData.SoldierData data, double radius) {
        int idx = Math.max(0, army.soldiers.indexOf(data));
        int total = Math.max(1, army.soldiers.size());
        double angle = idx * (Math.PI * 2.0 / total) + Math.toRadians(idx * 37.0);
        return new Vec3(centre.x + Math.cos(angle) * radius, centre.y, centre.z + Math.sin(angle) * radius);
    }

    private static LivingEntity rtsTarget(SpectraSoldierEntity e, SpectraArmyData army) {
        if (army.rtsTargetEntityId <= 0) return null;
        if (!(e.level() instanceof ServerLevel level)) return null;
        Entity ent = level.getEntity(army.rtsTargetEntityId);
        if (ent instanceof LivingEntity le && le.isAlive()) return le;
        army.rtsTargetEntityId = -1; // цель мертва/пропала — сброс (подсветка на клиенте гаснет)
        return null;
    }

    private static Entity escortEntity(SpectraSoldierEntity e, SpectraArmyData army) {
        if (army.escortEntityId <= 0) return null;
        if (!(e.level() instanceof ServerLevel level)) return null;
        Entity ent = level.getEntity(army.escortEntityId);
        if (ent != null && ent.isAlive()) return ent;
        army.escortEntityId = -1; // сопровождаемый мёртв/пропал — сброс
        return null;
    }

    private static LivingEntity nearestEnemyPlayerTo(SpectraSoldierEntity soldier, Vec3 centre, double range, ServerPlayer owner) {
        if (!(soldier.level() instanceof ServerLevel level)) return null;
        LivingEntity best = null;
        double bestSq = range * range;
        for (ServerPlayer p : playersOf(level)) {
            if (p.getUUID().equals(owner.getUUID())) continue;
            if (!p.isAlive() || p.isSpectator()) continue;
            double dSq = p.position().distanceTo(centre);
            if (dSq < bestSq) {
                bestSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private static LivingEntity nearestHostileMob(SpectraSoldierEntity soldier) {
        if (!(soldier.level() instanceof ServerLevel level)) return null;
        return nearestHostileMobNear(level, soldier.position(), 12.0);
    }

    private static LivingEntity nearestHostileMobNear(ServerLevel level, Vec3 centre, double range) {
        LivingEntity best = null;
        double bestSq = range * range;
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Monster) || !e.isAlive() || e instanceof SpectraSoldierEntity) continue;
            double dSq = e.position().distanceToSqr(centre);
            if (dSq < bestSq) {
                bestSq = dSq;
                best = (LivingEntity) e;
            }
        }
        return best;
    }

    private static List<ServerPlayer> playersOf(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        if (level.getServer() == null) return out;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.level() == level) out.add(p);
        }
        return out;
    }

    public static boolean hasEnemyPlayerNear(SpectraSoldierEntity soldier, double radius) {
        if (!(soldier.level() instanceof ServerLevel level)) return false;
        for (ServerPlayer p : playersOf(level)) {
            if (p.getUUID().equals(soldier.getOwnerUuid())) continue;
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p.position().distanceTo(soldier.position()) <= radius) return true;
        }
        return false;
    }

    // ================= смерть бойца =================

    public static void onSoldierDeath(SpectraSoldierEntity entity, DamageSource source) {
        UUID ownerUuid = entity.getOwnerUuid();
        if (ownerUuid == null) return;
        if (!(entity.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        if (server == null) return;
        SpectraArmyData army = SpectraStore.get(ownerUuid);
        if (army == null) return;
        SpectraArmyData.SoldierData data = army.soldierById(entity.getSoldierId());
        if (data == null) return;

        ServerPlayer owner = server.getPlayerList().getPlayer(ownerUuid);
        data.entity = null;

        if (data.general) {
            army.generalRespawnAt = System.currentTimeMillis() + SpectraConfig.CD_GENERAL_RESPAWN;
            if (army.rtsActive) exitRts(army);
            if (owner != null) msg(owner, "spectra.msg.general_dead");
        } else {
            army.soldiers.remove(data);
            if (owner != null) msg(owner, "spectra.msg.soldier_dead");
        }
        SpectraStore.save(server);
    }

    // ================= спавн / телепорты =================

    private static void ensureGeneral(ServerPlayer player, SpectraArmyData army) {
        SpectraArmyData.SoldierData gen = army.general();
        if (gen == null) {
            gen = new SpectraArmyData.SoldierData(army.nextSoldierId++, true);
            army.soldiers.add(gen);
            spawnSoldierNear(player, army, gen);
            SpectraStore.save(player.level().getServer());
        }
        // Если сущность потеряна (чанк выгружен) — её вернёт призыв через teleportSoldierTo,
        // чтобы не плодить дубликаты каждый тик.
    }

    private static SpectraSoldierEntity findEntityAnywhere(MinecraftServer server, UUID owner, int soldierId) {
        if (server == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity ent : level.getAllEntities()) {
                if (ent instanceof SpectraSoldierEntity e
                        && e.getSoldierId() == soldierId && owner.equals(e.getOwnerUuid())) {
                    return e;
                }
            }
        }
        return null;
    }

    private static void reconcile(ServerPlayer owner, SpectraArmyData army) {
        ServerLevel level = (ServerLevel) owner.level();
        for (SpectraArmyData.SoldierData s : army.soldiers) {
            SpectraSoldierEntity found = null;
            if (s.entity != null && s.entity.isAlive() && !s.entity.isRemoved()) found = s.entity;
            if (found == null) {
                for (Entity ent : level.getAllEntities()) {
                    if (ent instanceof SpectraSoldierEntity e
                            && e.getSoldierId() == s.id && army.owner.equals(e.getOwnerUuid())) {
                        found = e;
                        break;
                    }
                }
            }
            s.entity = found;
        }
    }

    private static SpectraSoldierEntity spawnSoldierNear(ServerPlayer owner, SpectraArmyData army,
                                                         SpectraArmyData.SoldierData data) {
        ServerLevel level = (ServerLevel) owner.level();
        SpectraSoldierEntity e = new SpectraSoldierEntity(SpectraEntities.SPECTRA_SOLDIER, level);
        Vec3 pos = findSafePos(level, owner.position());
        e.snapTo(pos.x, pos.y, pos.z, owner.getYRot(), 0.0f);
        e.bind(army.owner, data.id, data.general);
        applySoldierName(e, data);
        if (!data.general || data.tier > 0) e.applyTierEquipment(data.tier);
        level.addFreshEntity(e);
        data.entity = e;
        return e;
    }

    private static void teleportSoldierTo(ServerPlayer owner, SpectraArmyData army, SpectraArmyData.SoldierData data) {
        reconcile(owner, army);
        SpectraSoldierEntity e = data.entity;
        if ((e == null || !e.isAlive()) && owner.level().getServer() != null) {
            e = findEntityAnywhere(owner.level().getServer(), army.owner, data.id);
        }
        Vec3 pos = findSafePos((ServerLevel) owner.level(), owner.position());
        if (e == null || !e.isAlive()) {
            spawnSoldierNear(owner, army, data);
            return;
        }
        if (e.level() != owner.level()) {
            e.discard();
            spawnSoldierNear(owner, army, data);
            return;
        }
        e.snapTo(pos.x, pos.y, pos.z, owner.getYRot(), 0.0f);
        e.setDeltaMovement(Vec3.ZERO);
        e.stopMoving();
        data.entity = e;
    }

    private static void teleportPlayerToBase(ServerPlayer player, SpectraArmyData army) {
        MinecraftServer server = player.level().getServer();
        if (army.base != null && server != null) {
            try {
                Identifier dimId = Identifier.parse(army.base.dimension);
                if (dimId != null) {
                    ServerLevel dest = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
                    if (dest != null) {
                        player.teleportTo(dest, army.base.x, army.base.y, army.base.z,
                java.util.Collections.<net.minecraft.world.entity.Relative>emptySet(), player.getYRot(), player.getXRot(), false);
                        return;
                    }
                }
            } catch (Exception ignored) {}
        }
        // 26.4: спавн мира — LevelData.getRespawnData().pos() (javap CI подтверждён).
        BlockPos spawn = player.level().getLevelData().getRespawnData().pos();
        player.teleportTo(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
    }

    private static Vec3 findSafePos(ServerLevel level, Vec3 centre) {
        BlockPos base = BlockPos.containing(centre);
        for (int ring = 0; ring < 6; ring++) {
            double r = 1.5 + ring;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0 + ring * 0.4;
                int x = base.getX() + (int) Math.round(Math.cos(a) * r);
                int z = base.getZ() + (int) Math.round(Math.sin(a) * r);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos feet = new BlockPos(x, base.getY() + dy, z);
                    if (!level.getBlockState(feet).isAir()) continue;
                    if (!level.getBlockState(feet.above()).isAir()) continue;
                    if (level.getBlockState(feet.below()).isAir()) continue;
                    return Vec3.atCenterOf(feet);
                }
            }
        }
        return centre.add(0, 1, 0);
    }

    // ================= действия из меню =================

    /** Микро-приказ может касаться нескольких бойцов: text = "id,id,..." (RON-стиль выбора группой). */
    private static java.util.List<SpectraArmyData.SoldierData> parseMicroSoldiers(SpectraArmyData army, SpectraPayloads.MenuActionPayload payload) {
        java.util.List<SpectraArmyData.SoldierData> out = new java.util.ArrayList<>();
        String text = payload.text() == null ? "" : payload.text().trim();
        if (text.isEmpty()) return out;
        for (String part : text.split(",")) {
            try {
                SpectraArmyData.SoldierData sd = army.soldierById(Integer.parseInt(part.trim()));
                if (sd != null && !out.contains(sd)) out.add(sd);
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    /** Ник бойца: без управляющих символов, до 24 символов; пусто = без ника. */
    private static String sanitizeName(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char ch : raw.trim().toCharArray()) {
            if (ch < 0x20 || ch == 0x7F) continue;
            sb.append(ch);
            if (sb.length() >= 24) break;
        }
        return sb.toString().trim();
    }

    /** Генерал всегда Obsessed_Spectra; обычный боец — ник, если задан, иначе «___». */
    private static void applySoldierName(SpectraSoldierEntity e, SpectraArmyData.SoldierData d) {
        if (d.general) {
            e.setCustomName(Component.literal(SpectraConfig.GENERAL_NAME));
            e.setCustomNameVisible(true);
        } else if (d.name != null && !d.name.isBlank()) {
            e.setCustomName(Component.literal(d.name));
            e.setCustomNameVisible(true);
        } else {
            e.setCustomName(Component.literal("___"));
            e.setCustomNameVisible(true);
        }
    }

    public static void handleAction(ServerPlayer player, SpectraPayloads.MenuActionPayload payload) {
        String action = payload.action() == null ? "" : payload.action();
        SpectraArmyData army = SpectraStore.getOrCreate(player.getUUID());

        if ("open_menu".equals(action)) {
            if (hasPower(player)) ensureGeneral(player, army);
            sendSnapshot(player, army, true);
            return;
        }

        if (!hasPower(player)) {
            msg(player, "spectra.msg.no_power");
            sendSnapshot(player, army, false);
            return;
        }
        ensureGeneral(player, army);
        MinecraftServer server = player.level().getServer();
        long now = System.currentTimeMillis();

        switch (action) {
            case "set_base" -> {
                army.base = new SpectraArmyData.BaseData(
                        player.level().dimension().identifier().toString(),
                        player.getX(), player.getY(), player.getZ());
                msg(player, "spectra.msg.base_set");
            }
            case "rts_pan" -> {
                army.rtsPanX = payload.a();
                army.rtsPanZ = payload.c();
            }
            case "rts_micro_move" -> {
                java.util.List<SpectraArmyData.SoldierData> targets = parseMicroSoldiers(army, payload);
                if (!targets.isEmpty()) {
                    for (SpectraArmyData.SoldierData sd : targets) {
                        sd.microTargetId = null;
                        sd.microAttackMove = false;
                        sd.microGoal = new Vec3(payload.a() + 0.5, payload.b(), payload.c() + 0.5);
                    }
                    if (!army.rtsActive) enterRts(player, army, SpectraConfig.MODE_ATTACK);
                }
            }
            case "rts_micro_attack" -> {
                java.util.List<SpectraArmyData.SoldierData> targets = parseMicroSoldiers(army, payload);
                if (!targets.isEmpty() && payload.a() > 0) {
                    for (SpectraArmyData.SoldierData sd : targets) {
                        sd.microGoal = null;
                        sd.microAttackMove = false;
                        sd.microTargetId = payload.a();
                    }
                    if (!army.rtsActive) enterRts(player, army, SpectraConfig.MODE_ATTACK);
                }
            }
            case "rts_micro_attackmove" -> {
                java.util.List<SpectraArmyData.SoldierData> targets = parseMicroSoldiers(army, payload);
                if (!targets.isEmpty()) {
                    for (SpectraArmyData.SoldierData sd : targets) {
                        sd.microTargetId = null;
                        sd.microGoal = new Vec3(payload.a() + 0.5, payload.b(), payload.c() + 0.5);
                        sd.microAttackMove = true;
                    }
                    if (!army.rtsActive) enterRts(player, army, SpectraConfig.MODE_ATTACK);
                }
            }
            case "rts_stop" -> {
                for (SpectraArmyData.SoldierData sd : parseMicroSoldiers(army, payload)) {
                    sd.microGoal = null;
                    sd.microTargetId = null;
                    sd.microAttackMove = false;
                    if (sd.entity != null && sd.entity.isAlive()) sd.entity.stopMoving();
                }
            }
            case "rename_soldier" -> {
                SpectraArmyData.SoldierData sd = army.soldierById(payload.a());
                if (sd != null && !sd.general) {
                    sd.name = sanitizeName(payload.text());
                    if (sd.entity != null && sd.entity.isAlive()) applySoldierName(sd.entity, sd);
                    msg(player, "spectra.msg.soldier_named", sd.name.isEmpty() ? ("#" + sd.id) : sd.name);
                    SpectraStore.save(player.level().getServer());
                } else {
                    msg(player, "spectra.msg.no_such");
                }
            }
            case "rts_mode" -> enterRts(player, army, clampMode(payload.a()));
            case "rts_exit" -> {
                exitRts(army);
                msg(player, "spectra.msg.rts_exit");
            }
            case "set_target" -> {
                if (!army.rtsActive) enterRts(player, army, SpectraConfig.MODE_ATTACK);
                army.rtsTargetEntityId = payload.a();
                army.lastOrderAt = now;
            }
            case "rts_escort" -> {
                if (!army.rtsActive) enterRts(player, army, SpectraConfig.MODE_ESCORT);
                army.escortEntityId = payload.a();
                army.rtsMode = SpectraConfig.MODE_ESCORT;
                army.lastOrderAt = now;
            }
            case "retreat_here" -> {
                enterRts(player, army, SpectraConfig.MODE_RETREAT);
                army.retreatPoint = new Vec3(payload.a(), payload.b(), payload.c());
                army.lastOrderAt = now;
            }
            case "create_soldier" -> {
                if (army.soldierCount() >= SpectraConfig.MAX_SOLDIERS) {
                    msg(player, "spectra.msg.max_soldiers");
                } else if (!player.isCreative() && (!countItem(player, Items.DIAMOND_BLOCK, SpectraConfig.COST_DIAMOND_BLOCK)
                        || !countItem(player, Items.GOLDEN_APPLE, SpectraConfig.COST_GOLDEN_APPLE))) {
                    msg(player, "spectra.msg.need_items");
                } else {
                    if (!player.isCreative()) {
                        consumeItem(player, Items.DIAMOND_BLOCK, SpectraConfig.COST_DIAMOND_BLOCK);
                        consumeItem(player, Items.GOLDEN_APPLE, SpectraConfig.COST_GOLDEN_APPLE);
                    }
                    SpectraArmyData.SoldierData s = new SpectraArmyData.SoldierData(army.nextSoldierId++, false);
                    s.name = sanitizeName(payload.text());
                    army.soldiers.add(s);
                    spawnSoldierNear(player, army, s);
                    msg(player, "spectra.msg.soldier_created");
                }
            }
            case "equip" -> {
                SpectraArmyData.SoldierData s = army.soldierById(payload.a());
                int tier = payload.b();
                if (s == null || s.general || s.tier >= tier || (tier != 1 && tier != 2)) {
                    msg(player, "spectra.msg.no_such");
                } else {
                    Item costItem = tier == 1 ? Items.DIAMOND : Items.NETHERITE_INGOT;
                    int cost = tier == 1 ? SpectraConfig.COST_EQUIP_DIAMOND : SpectraConfig.COST_EQUIP_NETHERITE;
                    if (!player.isCreative() && !countItem(player, costItem, cost)) {
                        msg(player, "spectra.msg.need_items");
                    } else {
                        if (!player.isCreative()) consumeItem(player, costItem, cost);
                        s.tier = tier;
                        if (s.entity != null && s.entity.isAlive()) {
                            s.entity.clearEquipmentAndReset();
                            s.entity.applyTierEquipment(tier);
                        }
                        msg(player, "spectra.msg.equip_ok");
                    }
                }
            }
            case "create_regiment" -> {
                if (army.regiments.size() >= SpectraConfig.MAX_REGIMENTS) {
                    msg(player, "spectra.msg.max_regiments");
                } else {
                    String name = cleanName(payload.text());
                    if (name.isEmpty()) name = "Полк " + (army.regiments.size() + 1);
                    army.regiments.add(new SpectraArmyData.RegimentData(army.nextRegimentId++, name));
                    msg(player, "spectra.msg.regiment_created");
                }
            }
            case "rename_regiment" -> {
                SpectraArmyData.RegimentData r = army.regimentById(payload.a());
                String name = cleanName(payload.text());
                if (r != null && !r.locked && !name.isEmpty()) r.name = name;
            }
            case "toggle_regiment" -> {
                SpectraArmyData.RegimentData r = army.regimentById(payload.a());
                if (r != null && !r.locked) r.enabled = payload.b() == 1;
            }
            case "assign" -> {
                SpectraArmyData.SoldierData s = army.soldierById(payload.a());
                int regId = payload.b();
                if (s != null && !s.general && (regId == -1 || army.regimentById(regId) != null)) {
                    s.regimentId = regId;
                }
            }
            case "summon_legion" -> {
                if (army.legionReadyAt > now) {
                    msg(player, "spectra.msg.summon_cd", formatRemaining(army.legionReadyAt - now));
                } else {
                    army.legionReadyAt = now + SpectraConfig.CD_LEGION_SUMMON;
                    for (SpectraArmyData.SoldierData s : new ArrayList<>(army.soldiers)) {
                        if (!s.general && s.regimentId >= 0) {
                            SpectraArmyData.RegimentData r = army.regimentById(s.regimentId);
                            if (r != null && !r.enabled) continue; // отключённые полки не призываются
                        }
                        teleportSoldierTo(player, army, s);
                    }
                }
            }
            case "summon_regiment" -> {
                SpectraArmyData.RegimentData r = army.regimentById(payload.a());
                if (r == null) {
                    msg(player, "spectra.msg.no_such");
                } else {
                    r.enabled = true;
                    for (SpectraArmyData.SoldierData s : army.soldiers) {
                        if (!s.general && s.regimentId == r.id) teleportSoldierTo(player, army, s);
                    }
                }
            }
            case "summon_soldier" -> {
                SpectraArmyData.SoldierData s = army.soldierById(payload.a());
                if (s == null) {
                    msg(player, "spectra.msg.no_such");
                } else {
                    teleportSoldierTo(player, army, s);
                }
            }
            default -> {
                // неизвестное действие — просто обновим снимок
            }
        }

        if (server != null) SpectraStore.save(server);
        sendSnapshot(player, army, false);
    }

    private static int clampMode(int mode) {
        return (mode >= 0 && mode <= 2) ? mode : SpectraConfig.MODE_ATTACK;
    }

    private static void enterRts(ServerPlayer player, SpectraArmyData army, int mode) {
        if (!army.generalAlive()) {
            msg(player, "spectra.msg.rts_no_general");
            return;
        }
        boolean wasActive = army.rtsActive;
        army.rtsActive = true;
        army.rtsMode = mode;
        army.rtsAnchor = player.position();
        army.rtsPanX = 0;
        army.rtsPanZ = 0;
        army.rtsCamY = 0;
        army.lastOrderAt = System.currentTimeMillis();
        if (mode == SpectraConfig.MODE_RETREAT && army.retreatPoint == null) {
            army.retreatPoint = player.position();
        }
        if (!wasActive) msg(player, "spectra.msg.rts_enter");
    }

    // ================= снимок для клиента =================

    public static void sendSnapshot(ServerPlayer player, SpectraArmyData army, boolean openMain) {
        long now = System.currentTimeMillis();
        SpectraSnapshot s = new SpectraSnapshot();
        s.openMain = openMain;
        if (army != null) {
            s.soldierCount = army.soldierCount();
            s.maxSoldiers = SpectraConfig.MAX_SOLDIERS;
            s.generalAlive = army.generalAlive();
            s.generalRespawnRemainingMs = Math.max(0L, army.generalRespawnAt - now);
            s.legionCdRemainingMs = Math.max(0L, army.legionReadyAt - now);
            s.totemCdRemainingMs = Math.max(0L, army.totemReadyAt - now);
            s.rtsActive = army.rtsActive;
            s.rtsMode = army.rtsMode;
            s.rtsTargetEntityId = army.rtsTargetEntityId;
            s.escortEntityId = army.escortEntityId;
            s.hasBase = army.base != null;

            for (SpectraArmyData.RegimentData r : army.regiments) {
                SpectraSnapshot.RegimentView v = new SpectraSnapshot.RegimentView();
                v.id = r.id;
                v.name = r.name;
                v.enabled = r.enabled;
                v.locked = r.locked;
                v.count = r.memberCount(army);
                s.regiments.add(v);
            }
            for (SpectraArmyData.SoldierData sd : army.soldiers) {
                SpectraSnapshot.SoldierView v = new SpectraSnapshot.SoldierView();
                v.id = sd.id;
                v.general = sd.general;
                v.tier = sd.tier;
                v.regimentId = sd.regimentId;
                v.deployed = sd.entity != null && sd.entity.isAlive() && !sd.entity.isRemoved();
                v.name = sd.name == null ? "" : sd.name;
                s.soldiers.add(v);
            }
        }
        ServerPlayNetworking.send(player, new SpectraPayloads.MenuSnapshotPayload(s));
    }

    // ================= утилиты =================

    public static boolean hasPower(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(SpectraItems.SPECTRA_POWER)) return true;
        }
        return false;
    }

    private static boolean countItem(ServerPlayer player, Item item, int min) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) total += st.getCount();
        }
        return total >= min;
    }

    private static void consumeItem(ServerPlayer player, Item item, int count) {
        int remaining = count;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.is(item)) continue;
            int take = Math.min(remaining, st.getCount());
            st.shrink(take);
            remaining -= take;
        }
    }

    private static String cleanName(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceAll("[\\u0000-\\u001F\\u007F]", "");
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    private static String formatRemaining(long ms) {
        long totalSec = ms / 1000L;
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return min > 0 ? (min + " мин " + sec + " с") : (sec + " с");
    }

    public static void msg(ServerPlayer player, String key, String... args) {
        if (args == null || args.length == 0) {
            player.sendSystemMessage(Component.translatable(key));
        } else {
            player.sendSystemMessage(Component.translatable(key, (Object[]) args));
        }
    }
}
