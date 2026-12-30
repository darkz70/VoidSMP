package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * РТС-камера (26.4): тело игрока стоит на месте (сервер его держит), а камера
 * дополнительно смещается на клиентский offset (WASD/пробел/shift),
 * ограниченный лимитами ±50 по горизонтали и ±7 по вертикали.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Inject(method = "update", at = @At("TAIL"))
    private void voidspectra$applyRtsOffset(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) return;
        Camera self = (Camera) (Object) this;
        Entity focused = self.entity();
        if (focused != client.player) return;

        Vec3 base = focused.position();
        setPosition(new Vec3(
                base.x + SpectraClientState.offsetX,
                base.y + SpectraClientState.offsetY + 1.0,
                base.z + SpectraClientState.offsetZ
        ));
    }
}
