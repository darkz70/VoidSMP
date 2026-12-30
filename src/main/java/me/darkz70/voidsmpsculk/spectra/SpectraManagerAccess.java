package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Тонкий мост entity <-> manager, чтобы не таскать тяжёлую логику в сущность.
 */
public final class SpectraManagerAccess {

    private SpectraManagerAccess() {}

    public static boolean pvpContext(SpectraSoldierEntity entity) {
        return SpectraManager.hasEnemyPlayerNear(entity, SpectraConfig.PVP_BLOCK_RADIUS);
    }

    public static void onSoldierDeath(SpectraSoldierEntity entity, DamageSource source) {
        SpectraManager.onSoldierDeath(entity, source);
    }

    public static void onOwnerBodyDeath(SpectraSoldierEntity entity) {
        SpectraManager.onOwnerBodyDeath(entity);
    }
}
