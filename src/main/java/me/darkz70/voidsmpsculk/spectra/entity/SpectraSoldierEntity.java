package me.darkz70.voidsmpsculk.spectra.entity;

import me.darkz70.voidsmpsculk.spectra.SpectraConfig;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ai.attribute.DefaultAttributeContainer;
import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

/**
 * Боец Спектры (или генерал): игрокоподобная сущность с чёрным скином.
 * ИИ здесь нет ванильного — движением рулит {@code SpectraManager.tickSoldier},
 * который вызывает setGoal()/attackTarget() через публичные методы ниже.
 * Это надёжнее, чем Goal-селекторы под разные версии маппингов.
 */
public class SpectraSoldierEntity extends PathAwareEntity {

    private UUID ownerUuid;
    private int soldierId = -1;
    private boolean general = false;

    // состояние ломания блока
    private BlockPos breakingPos = null;
    private int breakProgress = 0;
    private int attackCooldown = 0;
    private Vec3d goal = null;

    public SpectraSoldierEntity(EntityType<? extends SpectraSoldierEntity> type, World world) {
        super(type, world);
        this.setEquipmentDropChance(EquipmentSlot.HEAD, 0.0f);
        this.setEquipmentDropChance(EquipmentSlot.CHEST, 0.0f);
        this.setEquipmentDropChance(EquipmentSlot.LEGS, 0.0f);
        this.setEquipmentDropChance(EquipmentSlot.FEET, 0.0f);
        this.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0f);
        this.setEquipmentDropChance(EquipmentSlot.OFFHAND, 0.0f);
        // у бойцов всегда есть немного булыжника на строительство
        this.getInventory().insertStack(new ItemStack(Items.COBBLESTONE, 32));
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, SpectraConfig.SOLDIER_MAX_HEALTH)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.27)
                .add(EntityAttributes.ATTACK_DAMAGE, 3.0)
                .add(EntityAttributes.ARMOR, 0.0)
                .add(EntityAttributes.FOLLOW_RANGE, 48.0);
    }

    // ---------------- привязка к владельцу/записи ----------------

    public void bind(UUID owner, int soldierId, boolean general) {
        this.ownerUuid = owner;
        this.soldierId = soldierId;
        this.general = general;
        var maxHealth = getAttributeInstance(EntityAttributes.MAX_HEALTH);
        double hp = general ? SpectraConfig.GENERAL_MAX_HEALTH : SpectraConfig.SOLDIER_MAX_HEALTH;
        if (maxHealth != null) maxHealth.setBaseValue(hp);
        this.setHealth((float) hp);
        if (general) {
            setCustomName(net.minecraft.text.Text.literal(SpectraConfig.GENERAL_NAME));
            setCustomNameVisible(true);
        } else {
            setCustomName(null);
            setCustomNameVisible(false);
        }
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public int getSoldierId() {
        return soldierId;
    }

    public boolean isGeneralEntity() {
        return general;
    }

    /** Положить снаряжение по тиру. Снаряжение никогда не выпадает (dropChance=0). */
    public void applyTierEquipment(int tier) {
        if (tier == SpectraConfig.TIER_DIAMOND) {
            equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        } else if (tier == SpectraConfig.TIER_NETHERITE) {
            equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            equipStack(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            // 3 тотема: 1 в офхенд (сработает ванильно), 2 в инвентарь как запас
            equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            this.getInventory().insertStack(new ItemStack(Items.TOTEM_OF_UNDYING, 2));
        }
    }

    // ---------------- движение/бой (вызывается менеджером) ----------------

    public void setGoal(Vec3d goal) {
        this.goal = goal;
    }

    public Vec3d getGoal() {
        return goal;
    }

    public boolean hasGoal() {
        return goal != null;
    }

    /** Атака с кулдауном в 1 секунду (tryAttack учитывает предмет в руке). */
    public boolean tryAttackWithCooldown(net.minecraft.entity.LivingEntity target) {
        if (attackCooldown > 0) return false;
        if (target == null || !target.isAlive()) return false;
        getLookControl().lookAt(target, 30.0f, 30.0f);
        boolean ok = tryAttack(target);
        if (ok) attackCooldown = 20;
        return ok;
    }

    public void stopMoving() {
        this.goal = null;
        getNavigation().stop();
    }

    @Override
    public void tick() {
        super.tick();
        if (attackCooldown > 0) attackCooldown--;

        if (!(getWorld() instanceof ServerWorld serverWorld)) return;

        // движение к цели
        if (goal != null) {
            double distSq = getPos().distanceTo(goal);
            if (distSq < 1.0) {
                getNavigation().stop();
            } else {
                // Пересчитываем путь раз в полсекунды, а не каждый тик
                if (serverWorld.getTime() % 10L == 0L) {
                    Path path = getNavigation().findPathTo(goal.x, goal.y, goal.z, 1);
                    if (path != null) getNavigation().startMovingAlong(path, 1.0);
                    else getNavigation().startMovingTo(goal.x, goal.y, goal.z, 1.0);
                }
                maybeBreakOrPlace(serverWorld);
            }
        }
    }

    /**
     * Если впереди блок, мешающий идти, и рядом есть враг-игрок (ПВП-контекст) —
     * ломает его вдвое медленнее игрока. Если под ногами провал — ставит булыжник.
     */
    private void maybeBreakOrPlace(ServerWorld world) {
        if (goal == null) return;
        if (!SpectraManagerAccess.pvpContext(this)) return; // только в ПВП

        Vec3d facing = Vec3d.fromPolar(0.0f, getYaw()).multiply(0.9);
        BlockPos feet = getBlockPos().add((int) Math.round(facing.x), 0, (int) Math.round(facing.z));
        BlockPos head = feet.up();

        BlockPos obstacle = null;
        if (isSolid(world, feet)) obstacle = feet;
        else if (isSolid(world, head)) obstacle = head;

        if (obstacle != null) {
            BlockState state = world.getBlockState(obstacle);
            float hardness = state.getHardness(world, obstacle);
            if (hardness < 0.0f) { // бедрок и т.п. не ломаем
                breakingPos = null;
                breakProgress = 0;
                return;
            }
            if (!obstacle.equals(breakingPos)) {
                breakingPos = obstacle.toImmutable();
                breakProgress = 0;
            }
            // Тиков на блок: как у игрока hardness*30, но боец в 2 раза медленнее
            int needed = Math.max(8, (int) (hardness * 30.0 / SpectraConfig.BLOCK_SPEED_MULTIPLIER));
            breakProgress++;
            if (breakProgress >= needed) {
                world.breakBlock(breakingPos, false);
                breakingPos = null;
                breakProgress = 0;
            }
            return;
        } else {
            breakingPos = null;
            breakProgress = 0;
        }

        // мост через провал: под ногами воздух и цель дальше — ставим свой булыжник
        BlockPos below = getBlockPos().down();
        if (world.getBlockState(below).isAir() && getPos().getY() - goal.y < 2.0) {
            ItemStack cobble = findCobble();
            if (!cobble.isEmpty()) {
                BlockPos placeAt = getBlockPos().add((int) Math.round(facing.x), -1, (int) Math.round(facing.z));
                if (world.getBlockState(placeAt).isAir()) {
                    world.setBlockState(placeAt, net.minecraft.block.Blocks.COBBLESTONE.getDefaultState());
                    cobble.decrement(1);
                }
            }
        }
    }

    private ItemStack findCobble() {
        for (int i = 0; i < getInventory().size(); i++) {
            ItemStack s = getInventory().getStack(i);
            if (s.isOf(Items.COBBLESTONE)) return s;
        }
        return ItemStack.EMPTY;
    }

    private boolean isSolid(World world, BlockPos pos) {
        BlockState s = world.getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(world, pos).isEmpty();
    }

    // ---------------- смерть/сохранение ----------------

    @Override
    public void onDeath(net.minecraft.entity.damage.DamageSource source) {
        super.onDeath(source);
        if (getWorld() instanceof ServerWorld) {
            SpectraManagerAccess.onSoldierDeath(this, source);
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (ownerUuid != null) nbt.putUuid("SpectraOwner", ownerUuid);
        nbt.putInt("SpectraSoldierId", soldierId);
        nbt.putBoolean("SpectraGeneral", general);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("SpectraOwner")) ownerUuid = nbt.getUuid("SpectraOwner");
        soldierId = nbt.getInt("SpectraSoldierId");
        general = nbt.getBoolean("SpectraGeneral");
        if (general) {
            setCustomName(net.minecraft.text.Text.literal(SpectraConfig.GENERAL_NAME));
            setCustomNameVisible(true);
        }
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false; // бойцы не деспавнятся сами
    }

    @Override
    protected MoveControl getMoveControl() {
        return super.getMoveControl();
    }
}
