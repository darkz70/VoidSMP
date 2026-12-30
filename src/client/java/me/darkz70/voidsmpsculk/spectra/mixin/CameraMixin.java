package me.darkz70.voidsmpsculk.spectra.mixin;

import me.darkz70.voidsmpsculk.spectra.client.SpectraClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.Projection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * РТС-камера (26.4): позиция считается от ЯКОРЯ (точки входа в РТС) плюс клиентский пан,
 * а НЕ от живого тела игрока. Сервер каждые тики телепортирует тело за паном (ради чанков),
 * и камера на сырой позиции тела дико дрожала — теперь тело на картинку не влияет.
 * Позиция и поворот сглаживаются во времени, высота следует за террейном под точкой
 * обзора (плавно, как в RON), проекция — настоящая ортографическая.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    @Final
    private Projection projection;

    // сглаженное состояние камеры (поля миксина живут на экземпляре Camera)
    private double smX, smY, smZ;
    private float smYaw;
    private boolean smInit = false;
    private long smEpoch = -1;
    private long lastNanos = 0;
    private double groundY = 0;
    private long lastGroundSampleMs = 0;
    private boolean groundInit = false;

    @Inject(method = "update", at = @At("TAIL"))
    private void voidspectra$applyRtsOffset(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!SpectraClientState.rtsActive) {
            smInit = false;
            groundInit = false;
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) return;
        Camera self = (Camera) (Object) this;
        Entity focused = self.entity();
        if (focused != client.player) return;

        if (!SpectraClientState.anchorValid) {
            SpectraClientState.captureAnchor(focused.position());
        }

        float targetYaw = focused.getYRot() + SpectraClientState.yawOffset;

        // высота террейна под точкой обзора — не чаще ~8 раз/сек, не ниже якоря
        long nowMs = System.currentTimeMillis();
        if (!groundInit || nowMs - lastGroundSampleMs >= 120) {
            lastGroundSampleMs = nowMs;
            double gy = SpectraClientState.anchorY;
            try {
                double fx = SpectraClientState.anchorX + SpectraClientState.offsetX;
                double fz = SpectraClientState.anchorZ + SpectraClientState.offsetZ;
                gy = client.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                        new BlockPos((int) Math.floor(fx), 0, (int) Math.floor(fz))).getY() + 2.0;
            } catch (Throwable ignored) {
            }
            groundY = Math.max(SpectraClientState.anchorY, gy);
            groundInit = true;
        }

        Vec3 target = SpectraClientState.rtsCameraPos(
                SpectraClientState.anchorBase(groundY), targetYaw);

        long nowNs = System.nanoTime();
        double dt = lastNanos == 0 ? 0.016 : (nowNs - lastNanos) / 1.0e9;
        lastNanos = nowNs;
        if (dt <= 0 || dt > 0.25) dt = 0.016;

        long epoch = SpectraClientState.anchorEpoch;
        if (!smInit || epoch != smEpoch) {
            smX = target.x;
            smY = target.y;
            smZ = target.z;
            smYaw = targetYaw;
            smEpoch = epoch;
            smInit = true;
        } else {
            double k = 1.0 - Math.exp(-18.0 * dt);
            smX += (target.x - smX) * k;
            smY += (target.y - smY) * k;
            smZ += (target.z - smZ) * k;
            float dYaw = targetYaw - smYaw;
            dYaw = (float) (dYaw - 360.0 * Math.floor(dYaw / 360.0 + 0.5));
            float kYaw = (float) (1.0 - Math.exp(-16.0 * dt));
            smYaw += dYaw * kYaw;
        }

        setPosition(new Vec3(smX, smY, smZ));
        setRotation(smYaw, SpectraClientState.RTS_PITCH);
        // Настоящая ортографическая проекция, как в Reign of Nether (OrthoViewMixin):
        // размер картинки задаёт только высота проекции, перспективы нет.
        float orthoH = SpectraClientState.orthoHeight();
        float aspect = (float) Math.max(1, client.getWindow().getWidth()) / (float) Math.max(1, client.getWindow().getHeight());
        this.projection.setupOrtho(0.05f, 512.0f, orthoH * aspect, orthoH, false);
    }
}
