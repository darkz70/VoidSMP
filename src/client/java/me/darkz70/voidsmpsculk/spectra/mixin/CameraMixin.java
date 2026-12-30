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
 * смещается на клиентский offset (WASD — пан ±150, пробел/shift — зум)
 * с фиксированным наклоном вниз 50° — вид как в Reign of Nether.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "update", at = @At("TAIL"))
    private void voidspectra$applyRtsOffset(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) return;
        Camera self = (Camera) (Object) this;
        Entity focused = self.entity();
        if (focused != client.player) return;

        float yaw = focused.getYRot() + SpectraClientState.yawOffset;
        setPosition(SpectraClientState.rtsCameraPos(focused.position(), yaw));
        setRotation(yaw, SpectraClientState.RTS_PITCH);
    }
}
