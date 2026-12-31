package me.darkz70.voidsmpsculk.spectra.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Общая РТС-математика прицеливания (экран РТС и внутриигровой курсор RON):
 * параллельные ортографические лучи от смещённой камеры + проекция мир→экран.
 */
public final class SpectraRtsAim {

    private SpectraRtsAim() {}

    public static Vec3 rayOrigin(Minecraft mc) {
        return SpectraClientState.rtsCameraPos(mc.player.position(),
                mc.player.getYRot() + SpectraClientState.yawOffset);
    }

    public static Vec3 rayDir(Minecraft mc) {
        return SpectraClientState.rtsViewDir(mc.player.getYRot() + SpectraClientState.yawOffset);
    }

    public static Vec3 cameraRight(Vec3 fwd) {
        return new Vec3(-fwd.z, 0, fwd.x).normalize();
    }

    public static Vec3 cameraUp(Vec3 fwd) {
        return cameraRight(fwd).cross(fwd);
    }

    /** Начало луча через курсор: при ортографии все лучи параллельны, начало смещено по плоскости камеры. */
    public static Vec3 cursorRayOrigin(Minecraft mc, int guiW, int guiH, double mx, double my) {
        float yaw = mc.player.getYRot() + SpectraClientState.yawOffset;
        Vec3 fwd = SpectraClientState.rtsViewDir(yaw);
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, guiW) / Math.max(1, guiH);
        double ndcX = (mx / Math.max(1, guiW)) * 2.0 - 1.0;
        double ndcY = 1.0 - (my / Math.max(1, guiH)) * 2.0;
        return rayOrigin(mc)
                .add(cameraRight(fwd).scale(ndcX * aspect * orthoH * 0.5))
                .add(cameraUp(fwd).scale(ndcY * orthoH * 0.5));
    }

    /** Мировая точка -> экранные координаты (линейно, как в ортопроекции; для рамки выбора и маркеров). */
    public static boolean projectToScreen(Minecraft mc, int guiW, int guiH, Vec3 world, double[] out) {
        Vec3 camPos = rayOrigin(mc);
        float yaw = mc.player.getYRot() + SpectraClientState.yawOffset;
        Vec3 fwd = SpectraClientState.rtsViewDir(yaw);
        Vec3 v = world.subtract(camPos);
        if (v.dot(fwd) <= 0) return false;
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, guiW) / Math.max(1, guiH);
        double halfH = orthoH * 0.5;
        double ndcX = v.dot(cameraRight(fwd)) / (halfH * aspect);
        double ndcY = v.dot(cameraUp(fwd)) / halfH;
        out[0] = (ndcX * 0.5 + 0.5) * guiW;
        out[1] = (0.5 - ndcY * 0.5) * guiH;
        return true;
    }

    public static Entity raycastEntityAt(Minecraft mc, int guiW, int guiH, double mx, double my) {
        float yaw = mc.player.getYRot() + SpectraClientState.yawOffset;
        return raycastEntityDir(mc, cursorRayOrigin(mc, guiW, guiH, mx, my), SpectraClientState.rtsViewDir(yaw));
    }

    public static BlockPos raycastBlockPosAt(Minecraft mc, int guiW, int guiH, double mx, double my) {
        float yaw = mc.player.getYRot() + SpectraClientState.yawOffset;
        return raycastBlockPosDir(mc, cursorRayOrigin(mc, guiW, guiH, mx, my), SpectraClientState.rtsViewDir(yaw));
    }

    public static BlockPos raycastBlockPosDir(Minecraft mc, Vec3 o, Vec3 d) {
        if (mc == null || mc.level == null) return null;
        for (double t = 0.5; t <= 96.0; t += 0.5) {
            Vec3 pt = o.add(d.scale(t));
            BlockPos bp = BlockPos.containing(pt);
            if (!mc.level.getBlockState(bp).isAir()) return bp;
        }
        return null;
    }

    public static Entity raycastEntityDir(Minecraft mc, Vec3 o, Vec3 d) {
        if (mc == null || mc.level == null) return null;
        Entity best = null;
        double bestT = 96.0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !e.isAlive()) continue;
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            double t = c.subtract(o).dot(d);
            if (t < 0.0 || t > bestT) continue;
            double dist = o.add(d.scale(t)).distanceTo(c);
            double rad = Math.max(e.getBbWidth(), e.getBbHeight()) * 0.75 + 0.5;
            if (dist <= rad) {
                best = e;
                bestT = t;
            }
        }
        return best;
    }
}
