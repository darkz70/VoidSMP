package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * РТС-оверлей как TopdownGui в RON: миникарта, уголки выбора, HP-бары, подсветка цели
 * и сопровождаемого, рамка протяжки. Один код — для экрана РТС и для мирового HUD (HudMixin).
 */
public final class SpectraRtsHud {

    private SpectraRtsHud() {}

    private static final int MAP_SIZE = 110;
    private static final int MAP_SPAN = 256;

    /** Мировой HUD: рисуется миксином Hud.extractRenderState при активной РТС без экрана. */
    public static void draw(GuiGraphicsExtractor context, Minecraft mc) {
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();
        drawBoxOverlay(context);
        drawSelectionMarkers(context, mc, guiW, guiH, SpectraClientState.microSelection);
        drawDamagedBars(context, mc, guiW, guiH, SpectraClientState.microSelection);
        drawTargetMarkers(context, mc, guiW, guiH, SpectraClientState.latest);
        drawMinimap(context, mc, guiW, guiH);
    }

    public static void drawBoxOverlay(GuiGraphicsExtractor context) {
        if (SpectraRtsWorldInput.dragMode != 1) return;
        int x0 = (int) Math.min(SpectraRtsWorldInput.startX, SpectraRtsWorldInput.curX);
        int x1 = (int) Math.max(SpectraRtsWorldInput.startX, SpectraRtsWorldInput.curX);
        int y0 = (int) Math.min(SpectraRtsWorldInput.startY, SpectraRtsWorldInput.curY);
        int y1 = (int) Math.max(SpectraRtsWorldInput.startY, SpectraRtsWorldInput.curY);
        context.fill(x0, y0, x1, y1, 0x2A00FF88);
        context.fill(x0, y0, x1, y0 + 1, 0xAA00FF88);
        context.fill(x0, y1 - 1, x1, y1, 0xAA00FF88);
        context.fill(x0, y0, x0 + 1, y1, 0xAA00FF88);
        context.fill(x1 - 1, y0, x1, y1, 0xAA00FF88);
    }

    public static void drawSelectionMarkers(GuiGraphicsExtractor context, Minecraft mc, int guiW, int guiH, Set<Integer> selection) {
        if (mc == null || mc.level == null || selection == null || selection.isEmpty()) return;
        double[] out = new double[2];
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof SpectraSoldierEntity se) || !selection.contains(se.getSoldierId())) continue;
            if (!SpectraRtsAim.projectToScreen(mc, guiW, guiH, se.position(), out)) continue;
            int cx = (int) out[0], cy = (int) out[1];
            drawCorners(context, cx, cy, 9, 4, 0xFF33FF66);
            drawHpBar(context, cx, cy, se);
        }
    }

    public static void drawDamagedBars(GuiGraphicsExtractor context, Minecraft mc, int guiW, int guiH, Set<Integer> selection) {
        if (mc == null || mc.level == null || mc.player == null) return;
        double[] out = new double[2];
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof SpectraSoldierEntity se) || se.getSoldierId() <= 0) continue;
            if (!mc.player.getUUID().equals(se.getOwnerUuid())) continue;
            if (selection != null && selection.contains(se.getSoldierId())) continue;
            if (se.getHealth() >= se.getMaxHealth()) continue;
            if (!SpectraRtsAim.projectToScreen(mc, guiW, guiH, se.position(), out)) continue;
            drawHpBar(context, (int) out[0], (int) out[1], se);
        }
    }

    public static void drawHpBar(GuiGraphicsExtractor context, int cx, int cy, SpectraSoldierEntity se) {
        float frac = se.getMaxHealth() > 0 ? se.getHealth() / se.getMaxHealth() : 1.0f;
        int bw = 26;
        int bx = cx - bw / 2, by = cy - 15;
        context.fill(bx, by, bx + bw, by + 3, 0xAA000000);
        int fw = (int) (bw * frac);
        if (fw > 0) {
            int barCol = frac > 0.5f ? 0xFF33FF66 : (frac > 0.25f ? 0xFFFFCC33 : 0xFFFF3333);
            context.fill(bx, by, bx + fw, by + 3, barCol);
        }
    }

    public static void drawCorners(GuiGraphicsExtractor context, int cx, int cy, int s, int t, int col) {
        context.fill(cx - s, cy - s, cx - s + t, cy - s + 1, col);
        context.fill(cx - s, cy - s, cx - s + 1, cy - s + t, col);
        context.fill(cx + s - t, cy - s, cx + s, cy - s + 1, col);
        context.fill(cx + s - 1, cy - s, cx + s, cy - s + t, col);
        context.fill(cx - s, cy + s - 1, cx - s + t, cy + s, col);
        context.fill(cx - s, cy + s - t, cx - s + 1, cy + s, col);
        context.fill(cx + s - t, cy + s - 1, cx + s, cy + s, col);
        context.fill(cx + s - 1, cy + s - t, cx + s, cy + s, col);
    }

    public static void drawCornerMarker(GuiGraphicsExtractor context, Minecraft mc, int guiW, int guiH, Vec3 pos, int size, int col) {
        double[] out = new double[2];
        if (!SpectraRtsAim.projectToScreen(mc, guiW, guiH, pos, out)) return;
        drawCorners(context, (int) out[0], (int) out[1], size, 5, col);
    }

    public static Entity entityByNetworkId(Minecraft mc, int id) {
        if (mc == null || mc.level == null || id <= 0) return null;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent.getId() == id) return ent;
        }
        return null;
    }

    /** Подсветка цели (красная) и сопровождаемого (голубая) — как выделение юнита в RON. */
    public static void drawTargetMarkers(GuiGraphicsExtractor context, Minecraft mc, int guiW, int guiH, SpectraSnapshot snapshot) {
        if (snapshot == null || mc == null || mc.level == null) return;
        Entity target = entityByNetworkId(mc, snapshot.rtsTargetEntityId);
        if (target != null && target.isAlive()) {
            drawCornerMarker(context, mc, guiW, guiH, target.position().add(0, target.getBbHeight() + 0.3, 0), 13, 0xFFFF4040);
        }
        Entity escort = entityByNetworkId(mc, snapshot.escortEntityId);
        if (escort != null && escort.isAlive()) {
            drawCornerMarker(context, mc, guiW, guiH, escort.position().add(0, escort.getBbHeight() + 0.3, 0), 13, 0xFF33CCFF);
        }
    }

    public static void drawMinimap(GuiGraphicsExtractor context, Minecraft mc, int guiW, int guiH) {
        if (mc == null || mc.level == null || mc.player == null) return;
        int mx = 12, my = guiH - MAP_SIZE - 12;
        Vec3 c = mc.player.position();
        context.fill(mx, my, mx + MAP_SIZE, my + MAP_SIZE, 0xCC0A0A0A);
        int cells = 16;
        int cell = MAP_SIZE / cells;
        for (int i = 0; i < cells; i++) {
            for (int j = 0; j < cells; j++) {
                int wx = (int) Math.floor(c.x) + (i - cells / 2) * (MAP_SPAN / cells);
                int wz = (int) Math.floor(c.z) + (j - cells / 2) * (MAP_SPAN / cells);
                BlockPos hp = mc.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(wx, 0, wz));
                int col = minimapColor(mc.level.getBlockState(hp.below()));
                context.fill(mx + i * cell, my + j * cell, mx + i * cell + cell, my + j * cell + cell, col);
            }
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            int col = 0;
            int sz = 3;
            if (e instanceof SpectraSoldierEntity se && se.getSoldierId() > 0
                    && mc.player.getUUID().equals(se.getOwnerUuid())) {
                col = se.isGeneralEntity() ? 0xFF33DDFF : 0xFF33FF66;
                sz = se.isGeneralEntity() ? 4 : 3;
            } else if (e instanceof net.minecraft.world.entity.player.Player) {
                if (e == mc.player) continue;
                col = 0xFFFF3333;
            } else if (e instanceof net.minecraft.world.entity.monster.Monster) {
                col = 0xFFFF9933;
            }
            if (col == 0) continue;
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (Math.abs(dx) > MAP_SPAN / 2.0 || Math.abs(dz) > MAP_SPAN / 2.0) continue;
            int px = mx + (int) ((dx / MAP_SPAN + 0.5) * MAP_SIZE);
            int py = my + (int) ((dz / MAP_SPAN + 0.5) * MAP_SIZE);
            context.fill(px - sz / 2, py - sz / 2, px - sz / 2 + sz, py - sz / 2 + sz, col);
        }
        double orthoH = SpectraClientState.orthoHeight();
        double aspect = (double) Math.max(1, guiW) / Math.max(1, guiH);
        int vw = (int) (orthoH * aspect / MAP_SPAN * MAP_SIZE);
        int vh = (int) (orthoH / MAP_SPAN * MAP_SIZE);
        int cx = mx + MAP_SIZE / 2, cy = my + MAP_SIZE / 2;
        int frame = 0x99FFFFFF;
        context.fill(cx - vw / 2, cy - vh / 2, cx + vw / 2, cy - vh / 2 + 1, frame);
        context.fill(cx - vw / 2, cy + vh / 2 - 1, cx + vw / 2, cy + vh / 2, frame);
        context.fill(cx - vw / 2, cy - vh / 2, cx - vw / 2 + 1, cy + vh / 2, frame);
        context.fill(cx + vw / 2 - 1, cy - vh / 2, cx + vw / 2, cy + vh / 2, frame);
        context.fill(mx, my, mx + MAP_SIZE, my + 1, 0xFF555555);
        context.fill(mx, my + MAP_SIZE - 1, mx + MAP_SIZE, my + MAP_SIZE, 0xFF555555);
        context.fill(mx, my, mx + 1, my + MAP_SIZE, 0xFF555555);
        context.fill(mx + MAP_SIZE - 1, my, mx + MAP_SIZE, my + MAP_SIZE, 0xFF555555);
    }

    public static int minimapColor(BlockState st) {
        try {
            if (!st.getFluidState().isEmpty()) {
                return st.getFluidState().isSourceOfType(net.minecraft.world.level.material.Fluids.LAVA) ? 0xFFE65C00 : 0xFF2A4FD7;
            }
            if (st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) return 0xFF3E7A2E;
            if (st.is(net.minecraft.world.level.block.Blocks.SAND) || st.is(net.minecraft.world.level.block.Blocks.RED_SAND)) return 0xFFD9C98A;
            return 0xFF5A5A4A;
        } catch (Throwable t) {
            return 0xFF3A3A3A;
        }
    }
}
