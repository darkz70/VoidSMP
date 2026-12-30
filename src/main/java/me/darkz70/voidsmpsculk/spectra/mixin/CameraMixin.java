package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * РТС-камера (mojmap): тело игрока остаётся на месте (сервер его держит), а камера
 * дополнительно смещается на клиентский offset (WASD/пробел/shift),
 * ограниченный ±50 по горизонтали и ±7 по вертикали.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private Vec3 position;

    @Inject(method = "update", at = @At("TAIL"))
    private void voidspectra$applyRtsOffset(BlockGetter area, Entity focusedEntity, boolean thirdPerson,
                                             boolean inverseViewOrder, float tickDelta, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) return;
        if (focusedEntity != client.player) return;

        Vec3 base = focusedEntity.position();
        this.position = new Vec3(
                base.x + SpectraClientState.offsetX,
                base.y + SpectraClientState.offsetY + 1.0,
                base.z + SpectraClientState.offsetZ
        );
    }
}
