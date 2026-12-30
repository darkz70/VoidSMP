package me.darkz70.voidsmpsculk.spectra.entity;

import me.darkz70.voidsmpsculk.spectra.SpectraConfig;
import me.darkz70.voidsmpsculk.spectra.SpectraManagerAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Боец Спектры (или генерал): игрокоподобная сущность с чёрным скином (mojmap-имена, 26.x).
 * Движением рулит {@code SpectraManager.tickSoldier} через setGoal()/атаку.
 */
public class SpectraSoldierEntity extends PathfinderMob {

    // owner/id/general/тело — в синхронизируемых данных: клиент видит, чей это боец и кто он
    /** Можно ли ломать/строить блоки (только на пути к боевой/РТС-цели). */
    private boolean terrainAssist = false;

    /** UUID владельца НПЦ-тела — синхронизируется на клиент (иначе клиент не узнает скин игрока). */
    private static final EntityDataAccessor<String> OWNER_BODY_DATA =
            SynchedEntityData.defineId(SpectraSoldierEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> OWNER_DATA =
            SynchedEntityData.defineId(SpectraSoldierEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SOLDIER_ID_DATA =
            SynchedEntityData.defineId(SpectraSoldierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GENERAL_DATA =
            SynchedEntityData.defineId(SpectraSoldierEntity.class, EntityDataSerializers.BOOLEAN);

    /** Свой инвентарь бойца (булыжник на строительство, запасные тотемы). */
    private final SimpleContainer inventory = new SimpleContainer(9);

    // состояние ломания блока
    private BlockPos breakingPos = null;
    private int breakProgress = 0;
    private int attackCooldown = 0;
    private Vec3 goal = null;

    public SpectraSoldierEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setDropChance(EquipmentSlot.HEAD, 0.0f);
        this.setDropChance(EquipmentSlot.CHEST, 0.0f);
        this.setDropChance(EquipmentSlot.LEGS, 0.0f);
        this.setDropChance(EquipmentSlot.FEET, 0.0f);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        this.setDropChance(EquipmentSlot.OFFHAND, 0.0f);
        this.inventory.addItem(new ItemStack(Items.COBBLESTONE, 32));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER_BODY_DATA, "");
        builder.define(OWNER_DATA, "");
        builder.define(SOLDIER_ID_DATA, -1);
        builder.define(GENERAL_DATA, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, SpectraConfig.SOLDIER_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public SimpleContainer getSpectraInventory() {
        return inventory;
    }

    /** Сброс снаряжения перед новой экипировкой: слоты пусты, в инвентаре снова булыжник. */
    public void clearEquipmentAndReset() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, ItemStack.EMPTY);
        }
        inventory.clearContent();
        inventory.addItem(new ItemStack(Items.COBBLESTONE, 32));
    }

    // ---------------- привязка к владельцу/записи ----------------

    public void bind(UUID owner, int soldierId, boolean general) {
        setOwnerUuid(owner);
        setSoldierId(soldierId);
        setGeneralEntity(general);
        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        double hp = general ? SpectraConfig.GENERAL_MAX_HEALTH : SpectraConfig.SOLDIER_MAX_HEALTH;
        if (maxHealth != null) maxHealth.setBaseValue(hp);
        this.setHealth((float) hp);
        if (general) {
            setCustomName(Component.literal(SpectraConfig.GENERAL_NAME));
            setCustomNameVisible(true);
        } else {
            setCustomName(null);
            setCustomNameVisible(false);
        }
    }

    public UUID getOwnerUuid() {
        String s = entityData.get(OWNER_DATA);
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void setOwnerUuid(UUID owner) {
        entityData.set(OWNER_DATA, owner == null ? "" : owner.toString());
    }

    public int getSoldierId() {
        return entityData.get(SOLDIER_ID_DATA);
    }

    public void setSoldierId(int soldierId) {
        entityData.set(SOLDIER_ID_DATA, soldierId);
    }

    public boolean isGeneralEntity() {
        return entityData.get(GENERAL_DATA);
    }

    public void setGeneralEntity(boolean general) {
        entityData.set(GENERAL_DATA, general);
    }

    public UUID getOwnerBodyUuid() {
        String s = entityData.get(OWNER_BODY_DATA);
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void setOwnerBodyUuid(UUID ownerBodyUuid) {
        entityData.set(OWNER_BODY_DATA, ownerBodyUuid == null ? "" : ownerBodyUuid.toString());
    }

    public boolean isTerrainAssist() {
        return terrainAssist;
    }

    public void setTerrainAssist(boolean terrainAssist) {
        this.terrainAssist = terrainAssist;
    }

    /** Положить снаряжение по тиру. Снаряжение никогда не выпадает (dropChance=0). */
    public void applyTierEquipment(int tier) {
        if (tier == SpectraConfig.TIER_DIAMOND) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        } else if (tier == SpectraConfig.TIER_NETHERITE) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            // 3 тотема: 1 в офхенд (сработает ванильно), 2 в инвентарь как запас
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            this.inventory.addItem(new ItemStack(Items.TOTEM_OF_UNDYING, 2));
        }
    }

    // ---------------- движение/бой (вызывается менеджером) ----------------

    public void setGoal(Vec3 goal) {
        this.goal = goal;
    }

    public Vec3 getGoal() {
        return goal;
    }

    public boolean hasGoal() {
        return goal != null;
    }

    /** Удар с кулдауном 1 с: Mob.lookAt(target,...) поворачивает голову; меч — swing. */
    public boolean tryAttackWithCooldown(LivingEntity target) {
        if (attackCooldown > 0) return false;
        if (target == null || !target.isAlive()) return false;
        lookAt(target, 30.0f, 30.0f);
        // 26.4: swing требует SwingAnimation (Mob.swing(InteractionHand, SwingAnimation)) — визуал позже; урон — hurtServer ниже.
        if (level() instanceof ServerLevel serverLevel) {
            target.hurtServer(serverLevel, serverLevel.damageSources().mobAttack(this), swordDamage());
        }
        attackCooldown = 20;
        return true;
    }

    /** Урон по типу меча в руке (26.4: hurtServer + DamageSources.mobAttack). */
    private float swordDamage() {
        ItemStack w = getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (w.is(Items.NETHERITE_SWORD)) return 8.0f;
        if (w.is(Items.DIAMOND_SWORD)) return 7.0f;
        if (w.is(Items.IRON_SWORD)) return 6.0f;
        return 5.0f;
    }

    public void stopMoving() {
        this.goal = null;
        getNavigation().stop();
    }

    @Override
    public void tick() {
        super.tick();
        if (attackCooldown > 0) attackCooldown--;

        if (!(level() instanceof ServerLevel serverLevel)) return;

        // движение к цели
        if (goal != null) {
            double distSq = position().distanceToSqr(goal);
            if (distSq < 1.0) {
                getNavigation().stop();
            } else {
                // Пересчитываем путь раз в полсекунды, а не каждый тик
                if (serverLevel.getGameTime() % 10L == 0L) {
                    Path path = getNavigation().createPath(goal.x, goal.y, goal.z, 1);
                    if (path != null) getNavigation().moveTo(path, 1.0);
                    else getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
                }
                maybeBreakOrPlace(serverLevel);
            }
        }
    }

    /**
     * Если впереди блок, мешающий идти, и рядом есть враг-игрок (ПВП-контекст) —
     * ломает его вдвое медленнее игрока. Если под ногами провал — ставит булыжник.
     */
    private void maybeBreakOrPlace(ServerLevel level) {
        if (goal == null || !terrainAssist) return; // ломаем/строим только к цели (бой/приказ РТС)

        double yawRad = Math.toRadians(getYRot());
        Vec3 facing = new Vec3(-Math.sin(yawRad) * 0.9, 0, Math.cos(yawRad) * 0.9);
        BlockPos feet = blockPosition().offset((int) Math.round(facing.x), 0, (int) Math.round(facing.z));
        BlockPos head = feet.above();

        BlockPos obstacle = null;
        if (isSolid(level, feet)) obstacle = feet;
        else if (isSolid(level, head)) obstacle = head;

        if (obstacle != null) {
            BlockState state = level.getBlockState(obstacle);
            float hardness = state.getDestroySpeed(level, obstacle);
            if (hardness < 0.0f) { // бедрок и т.п. не ломаем
                breakingPos = null;
                breakProgress = 0;
                return;
            }
            if (!obstacle.equals(breakingPos)) {
                breakingPos = obstacle.immutable();
                breakProgress = 0;
            }
            // Тиков на блок: как у игрока hardness*30, но боец в 2 раза медленнее
            int needed = Math.max(8, (int) (hardness * 30.0 / SpectraConfig.BLOCK_SPEED_MULTIPLIER));
            breakProgress++;
            if (breakProgress >= needed) {
                level.destroyBlock(breakingPos, false);
                breakingPos = null;
                breakProgress = 0;
            }
            return;
        } else {
            breakingPos = null;
            breakProgress = 0;
        }

        // столб вверх к высокой цели: прыжок, подстановка блока под себя в падении
        if (goal.y - position().y > 1.5) {
            if (onGround()) {
                setDeltaMovement(getDeltaMovement().x, 0.42, getDeltaMovement().z);
            } else if (getDeltaMovement().y < 0.05) {
                BlockPos belowFeet = blockPosition().below();
                if (level.getBlockState(belowFeet).isAir()) {
                    ItemStack cob = findCobbleOrRestock();
                    if (!cob.isEmpty()) {
                        level.setBlock(belowFeet, Blocks.COBBLESTONE.defaultBlockState(), 3);
                        cob.shrink(1);
                    }
                }
            }
            return;
        }

        // мост через провал: под ногами воздух и цель не сильно ниже — ставим свой булыжник
        BlockPos below = blockPosition().below();
        if (level.getBlockState(below).isAir() && position().y - goal.y < 2.0) {
            ItemStack cobble = findCobbleOrRestock();
            if (!cobble.isEmpty()) {
                BlockPos placeAt = blockPosition().offset((int) Math.round(facing.x), -1, (int) Math.round(facing.z));
                if (level.getBlockState(placeAt).isAir()) {
                    level.setBlock(placeAt, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    cobble.shrink(1);
                }
            }
        }
    }

    /** Булыжник из инвентаря; закончился — армия Спектры подкидывает ещё (стройку к цели не прерываем). */
    private ItemStack findCobbleOrRestock() {
        ItemStack s = findCobble();
        if (s.isEmpty()) {
            inventory.addItem(new ItemStack(Items.COBBLESTONE, 64));
            s = findCobble();
        }
        return s;
    }

    private ItemStack findCobble() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack s = inventory.getItem(i);
            if (s.is(Items.COBBLESTONE)) return s;
        }
        return ItemStack.EMPTY;
    }

    private boolean isSolid(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(level, pos).isEmpty();
    }

    // ---------------- смерть/сохранение ----------------

    // Ванильный death-broadcast подавлен миксином CombatTrackerMixin.

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel) {
            if (getOwnerBodyUuid() != null) {
                SpectraManagerAccess.onOwnerBodyDeath(this);
            } else {
                SpectraManagerAccess.onSoldierDeath(this, source);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        UUID ou = getOwnerUuid();
        if (ou != null) out.putString("SpectraOwner", ou.toString());
        out.putInt("SpectraSoldierId", getSoldierId());
        out.putBoolean("SpectraGeneral", isGeneralEntity());
        UUID ob = getOwnerBodyUuid();
        if (ob != null) out.putString("SpectraOwnerBody", ob.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        in.read("SpectraOwner", com.mojang.serialization.Codec.STRING).ifPresent(s -> {
            try { setOwnerUuid(UUID.fromString(s)); } catch (IllegalArgumentException ignored) { }
        });
        setSoldierId(in.read("SpectraSoldierId", com.mojang.serialization.Codec.INT).orElse(-1));
        setGeneralEntity(in.read("SpectraGeneral", com.mojang.serialization.Codec.BOOL).orElse(false));
        in.read("SpectraOwnerBody", com.mojang.serialization.Codec.STRING).ifPresent(s -> {
            try { setOwnerBodyUuid(UUID.fromString(s)); } catch (IllegalArgumentException ignored) { }
        });
        if (isGeneralEntity()) {
            setCustomName(Component.literal(SpectraConfig.GENERAL_NAME));
            setCustomNameVisible(true);
        }
    }

    // 26.4: removeWhenFarAway в Mob с другой сигнатурой — override убран, бойцы персистентны через SpectraStore.
}
