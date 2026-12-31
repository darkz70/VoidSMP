package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraBaseScreen;
import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraRtsScreen;
import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraMainMenuScreen;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;

/**
 * Клиент (mojmap, 26.x): клавиша G открывает меню, WASD двигает РТС-виду, рендер бойцов.
 */
public class SpectraClient implements ClientModInitializer {

    public static KeyMapping openMenuKey;
    public static KeyMapping rtsForward, rtsBack, rtsLeft, rtsRight, rtsUp, rtsDown, rtsRotL, rtsRotR;
    public static KeyMapping rtsStop, rtsCtrl;
    public static final java.util.List<KeyMapping> rtsGroupKeys = new java.util.ArrayList<>();
    public static final java.util.List<KeyMapping> rtsBookmarks = new java.util.ArrayList<>();
    private static final KeyMapping.Category MENU_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("voidspectra", "spectra"));

    @Override
    public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(
                SpectraSoldierEntityRenderer.MODEL_LAYER,
                () -> LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64));
        // Рендерер бойца регистрируется миксином EntityRenderersMixin (Fabric EntityRendererRegistry в 26.4 удалён).

        // 26.4: KeyBindingHelper и LWJGL отсутствуют — KeyMapping сам регистрируется в конструкторе;
        // код клавиши берём через InputConstants.getKey("key.keyboard.g").
        openMenuKey = new KeyMapping(
                "key.voidspectra.open_menu",
                InputConstants.getKey("key.keyboard.g").getValue(),
                MENU_CATEGORY);
        // РТС-движение: свои биндинги (26.4 без LWJGL; isDown работает при закрытом экране).
        rtsForward = new KeyMapping("key.voidspectra.rts_forward", InputConstants.getKey("key.keyboard.w").getValue(), MENU_CATEGORY);
        rtsBack = new KeyMapping("key.voidspectra.rts_back", InputConstants.getKey("key.keyboard.s").getValue(), MENU_CATEGORY);
        rtsLeft = new KeyMapping("key.voidspectra.rts_left", InputConstants.getKey("key.keyboard.a").getValue(), MENU_CATEGORY);
        rtsRight = new KeyMapping("key.voidspectra.rts_right", InputConstants.getKey("key.keyboard.d").getValue(), MENU_CATEGORY);
        rtsUp = new KeyMapping("key.voidspectra.rts_up", InputConstants.getKey("key.keyboard.space").getValue(), MENU_CATEGORY);
        rtsDown = new KeyMapping("key.voidspectra.rts_down", InputConstants.getKey("key.keyboard.left.shift").getValue(), MENU_CATEGORY);
        rtsRotL = new KeyMapping("key.voidspectra.rts_rot_l", InputConstants.getKey("key.keyboard.q").getValue(), MENU_CATEGORY);
        rtsRotR = new KeyMapping("key.voidspectra.rts_rot_r", InputConstants.getKey("key.keyboard.e").getValue(), MENU_CATEGORY);
        rtsStop = new KeyMapping("key.voidspectra.rts_stop", InputConstants.getKey("key.keyboard.x").getValue(), MENU_CATEGORY);
        rtsCtrl = new KeyMapping("key.voidspectra.rts_ctrl", InputConstants.getKey("key.keyboard.left.control").getValue(), MENU_CATEGORY);
        for (int i = 1; i <= 9; i++) {
            rtsGroupKeys.add(new KeyMapping("key.voidspectra.rts_group_" + i,
                    InputConstants.getKey("key.keyboard." + i).getValue(), MENU_CATEGORY));
        }
        for (int i = 1; i <= 4; i++) {
            rtsBookmarks.add(new KeyMapping("key.voidspectra.rts_bookmark_" + i,
                    InputConstants.getKey("key.keyboard.f" + i).getValue(), MENU_CATEGORY));
        }

        ClientPlayNetworking.registerGlobalReceiver(
                SpectraPayloads.MenuSnapshotPayload.TYPE,
                (payload, context) -> context.client().execute(() -> handleSnapshot(payload.snapshot())));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (openMenuKey.consumeClick()) {
                ClientPlayNetworking.send(new SpectraPayloads.MenuActionPayload("open_menu"));
            }

            if (SpectraClientState.rtsActive) {
                tickRtsCameraInput(client);
                tickRtsExitKey();
            }
            SpectraRtsWorldInput.tick(client); // внутриигровой курсор RON (без экрана)
        });
    }

    private static void handleSnapshot(SpectraSnapshot snapshot) {
        SpectraClientState.applySnapshot(snapshot);
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        if (snapshot.openMain) {
            client.setScreenAndShow(new SpectraMainMenuScreen(snapshot));
        } else if (!SpectraClientState.rtsActive
                && SpectraClientState.activeBaseScreen instanceof SpectraRtsScreen) {
            client.setScreenAndShow(null); // РТС выключен (сервер) — РТС-экран больше не нужен
        } else if (SpectraClientState.activeBaseScreen != null) {
            SpectraClientState.activeBaseScreen.setSnapshot(snapshot);
        }
    }

    private static boolean prevEscDown = false;

    /** Esc в РТС = выход из РТС (страховка к onClose экрана РТС; антидубль 500мс там же). */
    private static void tickRtsExitKey() {
        boolean esc = InputConstants.isKeyDown(InputConstants.getKey("key.keyboard.escape").getValue());
        if (esc && !prevEscDown) {
            long now = System.currentTimeMillis();
            if (now - SpectraClientState.lastRtsExitSentMs > 500) {
                SpectraClientState.lastRtsExitSentMs = now;
                ClientPlayNetworking.send(new SpectraPayloads.MenuActionPayload("rts_exit"));
            }
        }
        prevEscDown = esc;
    }

    /** WASD — пан обзора (±150), пробел/shift — зум камеры относительно тела. */
    private static int lastPanX = Integer.MIN_VALUE;
    private static int lastPanZ = Integer.MIN_VALUE;

    private static void tickRtsCameraInput(Minecraft client) {
        if (rtsRotL.isDown()) SpectraClientState.yawOffset -= 1.5f;
        if (rtsRotR.isDown()) SpectraClientState.yawOffset += 1.5f;
        double yaw = Math.toRadians(client.player.getYRot() + SpectraClientState.yawOffset);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);          // вперёд
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);         // вправо
        double step = 1.0;

        if (rtsForward.isDown()) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; }
        if (rtsBack.isDown()) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; }
        if (rtsRight.isDown()) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; }
        if (rtsLeft.isDown()) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; }
        if (rtsUp.isDown()) SpectraClientState.offsetY += step * 1.5;
        if (rtsDown.isDown()) {
            SpectraClientState.offsetY -= step * 1.5;
        }
        SpectraClientState.clampOffset();
        // сервер двигает невидимое тело за паном (RON-стиль): шлём только при изменении блока
        int px = (int) Math.round(SpectraClientState.offsetX);
        int pz = (int) Math.round(SpectraClientState.offsetZ);
        if (px != lastPanX || pz != lastPanZ) {
            lastPanX = px;
            lastPanZ = pz;
            ClientPlayNetworking.send(new SpectraPayloads.MenuActionPayload("rts_pan", px, 0, pz));
        }
    }
}
