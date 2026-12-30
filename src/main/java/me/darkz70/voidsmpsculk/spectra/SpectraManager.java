package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Вся серверная логика «Власти Спектры»: владелец, армия, РТС, тотем, генерал.
 */
public final class SpectraManager {

    private static long tickCounter = 0L;

    private SpectraManager() {}

    // ================= события =================

    public static void registerEvents() {
        // Тотем: если кулдаун истёк и игрок с Властью получает смертельный урон —
        // отменяем смерть, телепортируем на базу, убиваем всех кроме генерала.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damageAmount) -> {
            if (!(entity instanceof ServerPlayerEntity player)) return true;
            if (!hasPower(player)) return true;
            SpectraArmyData army = SpectraStore.get(player.getUuid());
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
            player.clearStatusEffects();
            if (player.getServer() != null) SpectraStore.save(player.getServer());

            msg(player, "spectra.msg.totem");
            msg(player, "spectra.msg.base_tp");
            return false; // смерть отменена
        });

        // Свои бойцы не бьют владельца и друг друга.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Entity attacker = source.getAttacker();
            if (!(attacker instanceof SpectraSoldierEntity soldier)) return true;
            UUID owner = soldier.getOwnerUuid();
            if (owner == null) return true;
            if (entity instanceof ServerPlayerEntity p && p.getUuid().equals(owner)) return false;
            if (entity instanceof SpectraSoldierEntity other && owner.equals(other.getOwnerUuid())) return false;
            return true;
        });
    }

    // ================= тик сервера =================

    public static void tickServer(MinecraftServer server) {
        tickCounter++;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            boolean holding = hasPower(player);

            // тело владельца: 4 сердца + дебаффы, пока держит Власть
            applyOwnerBody(player, holding);

            SpectraArmyData army = SpectraStore.get(player.getUuid());
            if (!holding) {
                if (army != null && army.rtsActive) exitRts(army);
                continue;
            }

            army = SpectraStore.getOrCreate(player.getUuid());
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

            if (army.rtsActive) {
                tickRtsOwner(player, army);
            }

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

    private static void applyOwnerBody(ServerPlayerEntity player, boolean holding) {
        double desired = holding ? SpectraConfig.OWNER_MAX_HEALTH : 20.0;
        var attr = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null && Math.abs(attr.getBaseValue() - desired) > 0.01) {
            attr.setBaseValue(desired);
        }
        if (holding) {
            if (player.getHealth() > SpectraConfig.OWNER_MAX_HEALTH) {
                player.setHealth((float) SpectraConfig.OWNER_MAX_HEALTH);
            }
            if (tickCounter % 20L == 0L) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, SpectraConfig.OWNER_WEAKNESS, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 60, SpectraConfig.OWNER_MINING_FATIGUE, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, SpectraConfig.OWNER_SLOWNESS, false, false, true));
            }
        }
    }

    /** Тело в РТС стоит на месте; спам шифта выкидывает владельца из РТС. */
    private static void tickRtsOwner(ServerPlayerEntity player, SpectraArmyData army) {
        if (!army.generalAlive()) {
            exitRts(army);
            msg(player, "spectra.msg.rts_no_general");
            return;
        }
        if (army.rtsAnchor != null) {
            player.setVelocity(Vec3d.ZERO);
            if (player.getPos().distanceTo(army.rtsAnchor) > 0.75) {
                player.teleport(army.rtsAnchor.x, army.rtsAnchor.y, army.rtsAnchor.z);
            }
        }

        boolean sneaking = player.isSneaking();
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

    private static void exitRts(SpectraArmyData army) {
        army.rtsActive = false;
        army.rtsTargetEntityId = -1;
        army.wasSneaking = false;
        army.shiftToggles = 0;
        army.shiftWindowStart = 0L;
        army.rtsAnchor = null;
    }

    // ================= ИИ бойцов =================

    private static void tickSoldier(ServerPlayerEntity owner, SpectraArmyData army,
                                    SpectraArmyData.SoldierData data, SpectraSoldierEntity e) {
        // отключённый полк — боец стоит и ничего не делает (генерал не отключается)
        if (!data.general && data.regimentId >= 0) {
            SpectraArmyData.RegimentData reg = army.regimentById(data.regimentId);
            if (reg != null && !reg.enabled) {
                e.stopMoving();
                return;
            }
        }

        boolean generalDead = !army.generalAlive();
        Vec3d ownerPos = owner.getPos();
        LivingEntity target = null;
        Vec3d dest = ownerPos;

        if (army.rtsActive && !generalDead) {
            switch (army.rtsMode) {
                case SpectraConfig.MODE_ESCORT -> {
                    dest = formationPos(ownerPos, army, data, 3.0);
                    target = nearestEnemyPlayerTo(e, ownerPos, 16.0, owner);
                    if (target == null) target = nearestEnemyPlayerTo(e, e.getPos(), 10.0, owner);
                }
                case SpectraConfig.MODE_RETREAT -> {
                    boolean coiled = System.currentTimeMillis() - army.lastOrderAt > SpectraConfig.RTS_COIL_DELAY_MS;
                    Vec3d centre = coiled ? ownerPos : (army.retreatPoint != null ? army.retreatPoint : ownerPos);
                    double radius = coiled ? 2.0 : 3.0; // «скручивание»: плотное кольцо вокруг владельца
                    dest = formationPos(centre, army, data, radius);
                    double seeRange = coiled ? 5.0 : 12.0;
                    target = nearestEnemyPlayerTo(e, centre, seeRange, owner);
                }
                default -> { // MODE_ATTACK
                    target = rtsTarget(e, army);
                    if (target == null) target = nearestEnemyPlayerTo(e, ownerPos, 24.0, owner);
                    dest = target != null ? target.getPos() : formationPos(ownerPos, army, data, 4.0);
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
                Vec3d anchor = (gen != null && gen.entity != null && gen.entity.isAlive())
                        ? gen.entity.getPos() : ownerPos;
                dest = formationPos(anchor, army, data, 3.0);
            }
            target = nearestEnemyPlayerTo(e, e.getPos(), 16.0, owner);
        }

        if (target == null) target = nearestHostileMob(e);

        if (target != null && target.isAlive()) {
            double dist = e.getPos().distanceTo(target.getPos());
            if (dist <= 2.9) {
                e.stopMoving();
                e.tryAttackWithCooldown(target);
                return;
            }
            e.setGoal(target.getPos());
            return;
        }

        if (e.getPos().distanceTo(dest) <= 1.2) e.stopMoving();
        else e.setGoal(dest);
    }

    private static Vec3d formationPos(Vec3d centre, SpectraArmyData army, SpectraArmyData.SoldierData data, double radius) {
        int idx = Math.max(0, army.soldiers.indexOf(data));
        int total = Math.max(1, army.soldiers.size());
        double angle = idx * (Math.PI * 2.0 / total) + Math.toRadians(idx * 37.0);
        return new Vec3d(centre.x + Math.cos(angle) * radius, centre.y, centre.z + Math.sin(angle) * radius);
    }

    private static LivingEntity rtsTarget(SpectraSoldierEntity e, SpectraArmyData army) {
        if (army.rtsTargetEntityId <= 0) return null;
        if (!(e.getWorld() instanceof ServerWorld world)) return null;
        Entity ent = world.getEntityById(army.rtsTargetEntityId);
        return (ent instanceof LivingEntity le && le.isAlive()) ? le : null;
    }

    private static LivingEntity nearestEnemyPlayerTo(SpectraSoldierEntity soldier, Vec3d centre, double range, ServerPlayerEntity owner) {
        if (!(soldier.getWorld() instanceof ServerWorld world)) return null;
        LivingEntity best = null;
        double bestSq = range * range;
        for (ServerPlayerEntity p : playersOf(world)) {
            if (p.getUuid().equals(owner.getUuid())) continue;
            if (!p.isAlive() || p.isSpectator()) continue;
            double dSq = p.getPos().distanceTo(centre);
            if (dSq < bestSq) {
                bestSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private static LivingEntity nearestHostileMob(SpectraSoldierEntity soldier) {
        if (!(soldier.getWorld() instanceof ServerWorld world)) return null;
        Box box = soldier.getBoundingBox().expand(12.0);
        LivingEntity best = null;
        double bestSq = 12.0 * 12.0;
        for (HostileEntity mob : world.getEntitiesByClass(HostileEntity.class, box, m -> m.isAlive() && !(m instanceof SpectraSoldierEntity))) {
            double dSq = mob.getPos().distanceTo(soldier.getPos());
            if (dSq < bestSq) {
                bestSq = dSq;
                best = mob;
            }
        }
        return best;
    }

    private static List<ServerPlayerEntity> playersOf(ServerWorld world) {
        List<ServerPlayerEntity> out = new ArrayList<>();
        if (world.getServer() == null) return out;
        for (ServerPlayerEntity p : world.getServer().getPlayerManager().getPlayerList()) {
            if (p.getWorld() == world) out.add(p);
        }
        return out;
    }

    public static boolean hasEnemyPlayerNear(SpectraSoldierEntity soldier, double radius) {
        if (!(soldier.getWorld() instanceof ServerWorld world)) return false;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.getUuid().equals(soldier.getOwnerUuid())) continue;
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p.getPos().distanceTo(soldier.getPos()) <= radius) return true;
        }
        return false;
    }

    // ================= смерть бойца =================

    public static void onSoldierDeath(SpectraSoldierEntity entity, DamageSource source) {
        UUID ownerUuid = entity.getOwnerUuid();
        if (ownerUuid == null) return;
        MinecraftServer server = entity.getServer();
        if (server == null) return;
        SpectraArmyData army = SpectraStore.get(ownerUuid);
        if (army == null) return;
        SpectraArmyData.SoldierData data = army.soldierById(entity.getSoldierId());
        if (data == null) return;

        ServerPlayerEntity owner = server.getPlayerManager().getPlayer(ownerUuid);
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

    private static void ensureGeneral(ServerPlayerEntity player, SpectraArmyData army) {
        SpectraArmyData.SoldierData gen = army.general();
        if (gen == null) {
            gen = new SpectraArmyData.SoldierData(army.nextSoldierId++, true);
            army.soldiers.add(gen);
            spawnSoldierNear(player, army, gen);
            SpectraStore.save(player.getServer());
        }
        // Если сущность потеряна (чанк выгружен) — её вернёт призыв через teleportSoldierTo,
        // чтобы не плодить дубликаты каждый тик.
    }

    private static SpectraSoldierEntity findEntityAnywhere(MinecraftServer server, UUID owner, int soldierId) {
        if (server == null) return null;
        for (ServerWorld world : server.getWorlds()) {
            for (SpectraSoldierEntity e : world.getEntitiesByType(SpectraEntities.SPECTRA_SOLDIER,
                    ent -> ent.getSoldierId() == soldierId && owner.equals(ent.getOwnerUuid()))) {
                return e;
            }
        }
        return null;
    }

    private static void reconcile(ServerPlayerEntity owner, SpectraArmyData army) {
        ServerWorld world = owner.getServerWorld();
        for (SpectraArmyData.SoldierData s : army.soldiers) {
            SpectraSoldierEntity found = null;
            if (s.entity != null && s.entity.isAlive() && !s.entity.isRemoved()) found = s.entity;
            if (found == null) {
                for (SpectraSoldierEntity e : world.getEntitiesByType(SpectraEntities.SPECTRA_SOLDIER,
                        ent -> ent.getSoldierId() == s.id && army.owner.equals(ent.getOwnerUuid()))) {
                    found = e;
                    break;
                }
            }
            s.entity = found;
        }
    }

    private static SpectraSoldierEntity spawnSoldierNear(ServerPlayerEntity owner, SpectraArmyData army,
                                                         SpectraArmyData.SoldierData data) {
        ServerWorld world = owner.getServerWorld();
        SpectraSoldierEntity e = new SpectraSoldierEntity(SpectraEntities.SPECTRA_SOLDIER, world);
        Vec3d pos = findSafePos(world, owner.getPos());
        e.refreshPositionAndAngles(pos.x, pos.y, pos.z, owner.getYaw(), 0.0f);
        e.bind(army.owner, data.id, data.general);
        if (!data.general || data.tier > 0) e.applyTierEquipment(data.tier);
        world.spawnEntity(e);
        data.entity = e;
        return e;
    }

    private static void teleportSoldierTo(ServerPlayerEntity owner, SpectraArmyData army, SpectraArmyData.SoldierData data) {
        reconcile(owner, army);
        SpectraSoldierEntity e = data.entity;
        if ((e == null || !e.isAlive()) && owner.getServer() != null) {
            e = findEntityAnywhere(owner.getServer(), army.owner, data.id);
        }
        Vec3d pos = findSafePos(owner.getServerWorld(), owner.getPos());
        if (e == null || !e.isAlive()) {
            spawnSoldierNear(owner, army, data);
            return;
        }
        if (e.getWorld() != owner.getWorld()) {
            e.discard();
            spawnSoldierNear(owner, army, data);
            return;
        }
        e.refreshPositionAndAngles(pos.x, pos.y, pos.z, owner.getYaw(), 0.0f);
        e.setVelocity(Vec3d.ZERO);
        e.stopMoving();
        data.entity = e;
    }

    private static void teleportPlayerToBase(ServerPlayerEntity player, SpectraArmyData army) {
        MinecraftServer server = player.getServer();
        if (army.base != null && server != null) {
            try {
                Identifier dimId = Identifier.tryParse(army.base.dimension);
                if (dimId != null) {
                    ServerWorld dest = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimId));
                    if (dest != null) {
                        player.teleport(dest, army.base.x, army.base.y, army.base.z, player.getYaw(), player.getPitch());
                        return;
                    }
                }
            } catch (Exception ignored) {}
        }
        BlockPos spawn = player.getWorld().getSpawnPos();
        player.teleport(spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
    }

    private static Vec3d findSafePos(ServerWorld world, Vec3d centre) {
        BlockPos base = BlockPos.ofFloored(centre);
        for (int ring = 0; ring < 6; ring++) {
            double r = 1.5 + ring;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0 + ring * 0.4;
                int x = base.getX() + (int) Math.round(Math.cos(a) * r);
                int z = base.getZ() + (int) Math.round(Math.sin(a) * r);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos feet = new BlockPos(x, base.getY() + dy, z);
                    if (!world.getBlockState(feet).isAir()) continue;
                    if (!world.getBlockState(feet.up()).isAir()) continue;
                    if (world.getBlockState(feet.down()).isAir()) continue;
                    return Vec3d.ofCenter(feet);
                }
            }
        }
        return centre.add(0, 1, 0);
    }

    // ================= действия из меню =================

    public static void handleAction(ServerPlayerEntity player, SpectraPayloads.MenuActionPayload payload) {
        String action = payload.action() == null ? "" : payload.action();
        SpectraArmyData army = SpectraStore.getOrCreate(player.getUuid());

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
        MinecraftServer server = player.getServer();
        long now = System.currentTimeMillis();

        switch (action) {
            case "set_base" -> {
                army.base = new SpectraArmyData.BaseData(
                        player.getWorld().getRegistryKey().getValue().toString(),
                        player.getX(), player.getY(), player.getZ());
                msg(player, "spectra.msg.base_set");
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
            case "retreat_here" -> {
                enterRts(player, army, SpectraConfig.MODE_RETREAT);
                army.retreatPoint = new Vec3d(payload.a(), payload.b(), payload.c());
                army.lastOrderAt = now;
            }
            case "create_soldier" -> {
                if (army.soldierCount() >= SpectraConfig.MAX_SOLDIERS) {
                    msg(player, "spectra.msg.max_soldiers");
                    break;
                }
                if (!countItem(player, Items.DIAMOND_BLOCK, SpectraConfig.COST_DIAMOND_BLOCK)
                        || !countItem(player, Items.GOLDEN_APPLE, SpectraConfig.COST_GOLDEN_APPLE)) {
                    msg(player, "spectra.msg.need_items");
                    break;
                }
                consumeItem(player, Items.DIAMOND_BLOCK, SpectraConfig.COST_DIAMOND_BLOCK);
                consumeItem(player, Items.GOLDEN_APPLE, SpectraConfig.COST_GOLDEN_APPLE);
                SpectraArmyData.SoldierData s = new SpectraArmyData.SoldierData(army.nextSoldierId++, false);
                army.soldiers.add(s);
                spawnSoldierNear(player, army, s);
                msg(player, "spectra.msg.soldier_created");
            }
            case "equip" -> {
                SpectraArmyData.SoldierData s = army.soldierById(payload.a());
                int tier = payload.b();
                if (s == null || s.general || s.tier >= tier || (tier != 1 && tier != 2)) {
                    msg(player, "spectra.msg.no_such");
                    break;
                }
                Item costItem = tier == 1 ? Items.DIAMOND : Items.NETHERITE_INGOT;
                int cost = tier == 1 ? SpectraConfig.COST_EQUIP_DIAMOND : SpectraConfig.COST_EQUIP_NETHERITE;
                if (!countItem(player, costItem, cost)) {
                    msg(player, "spectra.msg.need_items");
                    break;
                }
                consumeItem(player, costItem, cost);
                s.tier = tier;
                if (s.entity != null && s.entity.isAlive()) {
                    for (EquipmentSlot slot : EquipmentSlot.values()) s.entity.equipStack(slot, ItemStack.EMPTY);
                    s.entity.getInventory().clear();
                    s.entity.getInventory().insertStack(new ItemStack(Items.COBBLESTONE, 32));
                    s.entity.applyTierEquipment(tier);
                }
                msg(player, "spectra.msg.equip_ok");
            }
            case "create_regiment" -> {
                if (army.regiments.size() >= SpectraConfig.MAX_REGIMENTS) {
                    msg(player, "spectra.msg.max_regiments");
                    break;
                }
                String name = cleanName(payload.text());
                if (name.isEmpty()) name = "Полк " + (army.regiments.size() + 1);
                army.regiments.add(new SpectraArmyData.RegimentData(army.nextRegimentId++, name));
                msg(player, "spectra.msg.regiment_created");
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
                    break;
                }
                army.legionReadyAt = now + SpectraConfig.CD_LEGION_SUMMON;
                for (SpectraArmyData.SoldierData s : new ArrayList<>(army.soldiers)) {
                    if (!s.general && s.regimentId >= 0) {
                        SpectraArmyData.RegimentData r = army.regimentById(s.regimentId);
                        if (r != null && !r.enabled) continue; // отключённые полки не призываются
                    }
                    teleportSoldierTo(player, army, s);
                }
            }
            case "summon_regiment" -> {
                SpectraArmyData.RegimentData r = army.regimentById(payload.a());
                if (r == null) {
                    msg(player, "spectra.msg.no_such");
                    break;
                }
                r.enabled = true;
                for (SpectraArmyData.SoldierData s : army.soldiers) {
                    if (!s.general && s.regimentId == r.id) teleportSoldierTo(player, army, s);
                }
            }
            case "summon_soldier" -> {
                SpectraArmyData.SoldierData s = army.soldierById(payload.a());
                if (s == null) {
                    msg(player, "spectra.msg.no_such");
                    break;
                }
                teleportSoldierTo(player, army, s);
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

    private static void enterRts(ServerPlayerEntity player, SpectraArmyData army, int mode) {
        if (!army.generalAlive()) {
            msg(player, "spectra.msg.rts_no_general");
            return;
        }
        boolean wasActive = army.rtsActive;
        army.rtsActive = true;
        army.rtsMode = mode;
        army.rtsAnchor = player.getPos();
        army.lastOrderAt = System.currentTimeMillis();
        if (mode == SpectraConfig.MODE_RETREAT && army.retreatPoint == null) {
            army.retreatPoint = player.getPos();
        }
        if (!wasActive) msg(player, "spectra.msg.rts_enter");
    }

    // ================= снимок для клиента =================

    public static void sendSnapshot(ServerPlayerEntity player, SpectraArmyData army, boolean openMain) {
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
                s.soldiers.add(v);
            }
        }
        ServerPlayNetworking.send(player, new SpectraPayloads.MenuSnapshotPayload(s));
    }

    // ================= утилиты =================

    public static boolean hasPower(ServerPlayerEntity player) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            if (player.getInventory().getStack(i).isOf(SpectraItems.SPECTRA_POWER)) return true;
        }
        return false;
    }

    private static boolean countItem(ServerPlayerEntity player, Item item, int min) {
        int total = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack st = player.getInventory().getStack(i);
            if (st.isOf(item)) total += st.getCount();
        }
        return total >= min;
    }

    private static void consumeItem(ServerPlayerEntity player, Item item, int count) {
        int remaining = count;
        for (int i = 0; i < player.getInventory().size() && remaining > 0; i++) {
            ItemStack st = player.getInventory().getStack(i);
            if (!st.isOf(item)) continue;
            int take = Math.min(remaining, st.getCount());
            st.decrement(take);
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

    public static void msg(ServerPlayerEntity player, String key, String... args) {
        if (args == null || args.length == 0) {
            player.sendMessage(Text.translatable(key), false);
        } else {
            player.sendMessage(Text.translatable(key, (Object[]) args), false);
        }
    }
}
