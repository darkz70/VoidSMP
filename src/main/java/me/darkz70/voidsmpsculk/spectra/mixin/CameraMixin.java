package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * РТС-камера: тело игрока остаётся на месте (сервер его держит), а камера
 * дополнительно смещается на клиентский offset (WASD/пробел/shift),
 * ограниченный ±50 по горизонтали и ±7 по вертикали.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private Vec3d pos;

    @Inject(method = "update", at = @At("TAIL"))
    private void voidspectra$applyRtsOffset(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                             boolean inverseViewOrder, float tickDelta, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;
        if (focusedEntity != client.player) return;

        Vec3d base = focusedEntity.getPos();
        this.pos = new Vec3d(
                base.x + SpectraClientState.offsetX,
                base.y + SpectraClientState.offsetY + 1.0,
                base.z + SpectraClientState.offsetZ
        );
    }
}
