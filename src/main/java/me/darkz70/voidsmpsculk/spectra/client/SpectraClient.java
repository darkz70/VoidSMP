package me.darkz70.voidsmpsculk.spectra.client;

import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraBaseScreen;
import me.darkz70.voidsmpsculk.spectra.client.screen.SpectraMainMenuScreen;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraEntities;
import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import me.darkz70.voidsmpsculk.spectra.network.SpectraPayloads;
import me.darkz70.voidsmpsculk.spectra.network.SpectraSnapshot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Клиент: клавиша G открывает меню, WASD двигает РТС-виду, рендер бойцов.
 */
public class SpectraClient implements ClientModInitializer {

    public static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(
                SpectraSoldierEntityRenderer.MODEL_LAYER,
                () -> PlayerEntityModel.getTexturedModelData(false));
        EntityRendererRegistry.register(SpectraEntities.SPECTRA_SOLDIER, SpectraSoldierEntityRenderer::new);

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.voidspectra.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "category.voidspectra"));

        ClientPlayNetworking.registerGlobalReceiver(
                SpectraPayloads.MenuSnapshotPayload.ID,
                (payload, context) -> context.client().execute(() -> handleSnapshot(payload.snapshot())));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (openMenuKey.wasPressed()) {
                ClientPlayNetworking.send(new SpectraPayloads.MenuActionPayload("open_menu"));
            }

            if (SpectraClientState.rtsActive && client.currentScreen == null) {
                tickRtsCameraInput(client);
            }
        });
    }

    private static void handleSnapshot(SpectraSnapshot snapshot) {
        SpectraClientState.applySnapshot(snapshot);
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (snapshot.openMain) {
            client.setScreen(new SpectraMainMenuScreen(snapshot));
        } else if (client.currentScreen instanceof SpectraBaseScreen base) {
            base.setSnapshot(snapshot);
        }
    }

    /** WASD — горизонталь (±50), пробел вверх / shift или C вниз (±7) относительно тела. */
    private static void tickRtsCameraInput(MinecraftClient client) {
        long handle = client.getWindow().getHandle();
        double yaw = Math.toRadians(client.player.getYaw());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);          // вперёд
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);         // вправо
        double step = 1.0;

        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_W)) { SpectraClientState.offsetX += fx * step; SpectraClientState.offsetZ += fz * step; }
        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_S)) { SpectraClientState.offsetX -= fx * step; SpectraClientState.offsetZ -= fz * step; }
        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_D)) { SpectraClientState.offsetX += rx * step; SpectraClientState.offsetZ += rz * step; }
        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_A)) { SpectraClientState.offsetX -= rx * step; SpectraClientState.offsetZ -= rz * step; }
        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_SPACE)) SpectraClientState.offsetY += step * 0.5;
        if (InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_C)) {
            SpectraClientState.offsetY -= step * 0.5;
        }
        SpectraClientState.clampOffset();
    }
}
