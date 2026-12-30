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
 * (CombatTracker#getDeathMessage) для них заменён пустым компонентом —
 * владелец получает spectra.msg.* лично через SpectraManager.
 * ВНИМАНИЕ: null в 26.4 нельзя — LivingEntity.die дёргает getString() без проверки
 * (краш сервера в latest.log 22:46 при смерти бойца).
 */
@Mixin(CombatTracker.class)
public abstract class CombatTrackerMixin {

    @Shadow
    private LivingEntity mob;

    @Inject(method = "getDeathMessage", at = @At("HEAD"), cancellable = true)
    private void voidspectra$suppressSoldierDeathMessage(CallbackInfoReturnable<Component> cir) {
        if (mob instanceof SpectraSoldierEntity) {
            cir.setReturnValue(Component.empty());
        }
    }
}
