package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Смерти бойцов Спектры не идут в общий чат: ванильный broadcast
 * (CombatTracker#getDeathMessage) для них подавлен — владелец получает
 * spectra.msg.* лично через SpectraManager.
 */
@Mixin(CombatTracker.class)
public abstract class CombatTrackerMixin {

    @Shadow
    private LivingEntity mob;

    @Inject(method = "getDeathMessage", at = @At("HEAD"), cancellable = true)
    private void voidspectra$suppressSoldierDeathMessage(CallbackInfoReturnable<Component> cir) {
        if (mob instanceof SpectraSoldierEntity) {
            cir.setReturnValue(null);
        }
    }
}
